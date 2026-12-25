package dev.tieredsmp.config;

import dev.tieredsmp.config.settings.PluginConfig;
import dev.tieredsmp.config.yaml.YamlDocument;
import dev.tieredsmp.util.MainThread;
import dev.tieredsmp.util.PluginLog;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;

/**
 * Loads, upgrades, edits and reloads {@code config.yml}.
 *
 * <p>Reading and writing the file happens on a background thread. The finished {@link PluginConfig} is then swapped in
 * on the main thread and everyone who registered with {@link #onChange(Consumer)} is told about it.
 */
public final class ConfigManager {

    /** Version of the bundled file. Must match {@code config-version} in the bundled {@code config.yml}. */
    public static final int CURRENT_VERSION = 1;

    private final Path file;
    private final String bundledText;
    private final YamlConfiguration bundled;
    private final PluginLog log;
    private final Executor background;
    private final Executor mainThread;
    private final List<Consumer<PluginConfig>> listeners = new ArrayList<>();
    private final Object fileLock = new Object();

    private volatile PluginConfig current;
    private volatile String loadedText = "";

    /**
     * Creates the manager. Nothing is read before {@link #loadNow()}.
     *
     * @param file        location of {@code config.yml}
     * @param bundledText content of the default file inside the jar
     * @param log         the logger
     * @param background  runs file access
     * @param mainThread  runs changes to the game
     */
    public ConfigManager(@NotNull Path file, @NotNull String bundledText, @NotNull PluginLog log,
                         @NotNull Executor background, @NotNull Executor mainThread) {
        this.file = file;
        this.bundledText = bundledText;
        this.log = log;
        this.background = background;
        this.mainThread = mainThread;
        try {
            this.bundled = parse(bundledText);
        } catch (InvalidConfigurationException impossible) {
            throw new IllegalStateException("The config.yml inside the jar is damaged", impossible);
        }
    }

    /**
     * Loads the file while the server starts.
     *
     * @throws ConfigException if the file has a YAML error. Starting with default settings instead could connect to
     *                         the wrong database, so the caller has to stop the plugin.
     */
    public void loadNow() throws ConfigException {
        swapIn(readFile());
    }

    /**
     * Loads the file again.
     *
     * @return completes on the main thread with the new settings, or fails with a {@link ConfigException}
     */
    public @NotNull CompletableFuture<PluginConfig> reload() {
        return MainThread.follow(mainThread, CompletableFuture.supplyAsync(() -> {
            try {
                return readFile();
            } catch (ConfigException broken) {
                throw new CompletionException(broken);
            }
        }, background)).thenApply(this::swapIn);
    }

    /**
     * Changes the file and loads it. Comments and formatting of the file are kept.
     *
     * @param change changes the document
     * @return completes on the main thread with the new settings, or fails with a {@link ConfigException}
     */
    public @NotNull CompletableFuture<PluginConfig> edit(@NotNull Consumer<YamlDocument> change) {
        return MainThread.follow(mainThread, CompletableFuture.supplyAsync(() -> {
            synchronized (fileLock) {
                try {
                    YamlDocument document = YamlDocument.parse(Files.readString(file, StandardCharsets.UTF_8));
                    change.accept(document);
                    String text = document.render();
                    Loaded loaded = convert(text);
                    write(text);
                    return loaded;
                } catch (ConfigException broken) {
                    throw new CompletionException(broken);
                } catch (IOException failed) {
                    throw new CompletionException(new ConfigException("The file could not be written.", failed));
                }
            }
        }, background)).thenApply(this::swapIn);
    }

    /**
     * Checks whether the file on disk differs from the loaded settings.
     *
     * @return {@code true} if someone edited the file
     */
    public boolean isChangedOnDisk() {
        try {
            return !Files.readString(file, StandardCharsets.UTF_8).equals(loadedText);
        } catch (IOException unreadable) {
            // An editor may be replacing the file right now. The next check will see the result.
            return false;
        }
    }

    /**
     * Returns the active settings.
     *
     * @return the settings, never {@code null} after {@link #loadNow()}
     */
    public @NotNull PluginConfig current() {
        return current;
    }

    /**
     * Runs an action now and after every reload.
     *
     * @param action receives the active settings, always on the main thread
     */
    public void onChange(@NotNull Consumer<PluginConfig> action) {
        listeners.add(action);
        action.accept(current);
    }

    private PluginConfig swapIn(Loaded loaded) {
        current = loaded.config();
        loadedText = loaded.text();
        log.setDebug(current.general().debug());
        listeners.forEach(listener -> listener.accept(current));
        return current;
    }

    private Loaded readFile() throws ConfigException {
        synchronized (fileLock) {
            try {
                if (Files.notExists(file)) {
                    Files.createDirectories(file.getParent());
                    Files.writeString(file, bundledText, StandardCharsets.UTF_8);
                }
                String text = Files.readString(file, StandardCharsets.UTF_8);
                return convert(upgradeIfOld(text));
            } catch (CharacterCodingException wrongEncoding) {
                throw new ConfigException("The file is not saved as UTF-8. Choose the encoding UTF-8 in your editor "
                        + "and save it again.", wrongEncoding);
            } catch (IOException failed) {
                throw new ConfigException("The file could not be read: " + failed.getMessage(), failed);
            }
        }
    }

    private Loaded convert(String text) throws ConfigException {
        try {
            List<String> problems = new ArrayList<>();
            PluginConfig config = PluginConfig.read(parse(text), bundled, problems);
            for (String problem : problems) {
                log.warn("config.yml > " + problem + " The default value is used.");
            }
            return new Loaded(config, text);
        } catch (InvalidConfigurationException invalid) {
            throw new ConfigException(shorten(invalid.getMessage()), invalid);
        }
    }

    private String upgradeIfOld(String text) throws IOException, ConfigException {
        int version;
        try {
            version = parse(text).getInt(ConfigUpgrader.VERSION_KEY, 0);
        } catch (InvalidConfigurationException invalid) {
            throw new ConfigException(shorten(invalid.getMessage()), invalid);
        }
        if (version >= CURRENT_VERSION) {
            return text;
        }
        ConfigUpgrader.Result result = new ConfigUpgrader().upgrade(text, bundledText, CURRENT_VERSION);
        Path backup = file.resolveSibling("config.backup-v" + version + ".yml");
        Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
        write(result.text());
        log.info("Upgraded config.yml to version " + CURRENT_VERSION + ". " + result.addedPaths().size()
                + " options were added, the old file is saved as " + backup.getFileName() + ".");
        result.addedPaths().forEach(path -> log.debug(() -> "New option: " + path));
        return result.text();
    }

    /** Writes to a second file first, so a crash can never leave a half-written config behind. */
    private void write(String text) throws IOException {
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temporary, text, StandardCharsets.UTF_8);
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
    }

    private static YamlConfiguration parse(String text) throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        return yaml;
    }

    /** YAML errors are long. The first lines name the position, the rest repeats it. */
    private static String shorten(String message) {
        return message == null ? "Invalid YAML." : message.lines().map(String::strip).filter(line -> !line.isEmpty())
                .limit(4).reduce((first, second) -> first + " " + second).orElse("Invalid YAML.");
    }

    /** Settings together with the text they were read from. */
    private record Loaded(PluginConfig config, String text) {
    }
}
