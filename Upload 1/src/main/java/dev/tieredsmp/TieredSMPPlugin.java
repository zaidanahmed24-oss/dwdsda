package dev.tieredsmp;

import dev.tieredsmp.admin.ConfigAdmin;
import dev.tieredsmp.admin.Diagnostics;
import dev.tieredsmp.admin.RankAdmin;
import dev.tieredsmp.animation.AnimationListener;
import dev.tieredsmp.animation.AnimationManager;
import dev.tieredsmp.bonus.BonusListener;
import dev.tieredsmp.bonus.BonusManager;
import dev.tieredsmp.command.CommandRegistrar;
import dev.tieredsmp.config.ConfigException;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.PluginConfig;
import dev.tieredsmp.config.settings.StorageSettings;
import dev.tieredsmp.display.RankDisplayManager;
import dev.tieredsmp.effect.EffectPlayer;
import dev.tieredsmp.gui.GuiManager;
import dev.tieredsmp.gui.ItemFactory;
import dev.tieredsmp.integration.BuildInfo;
import dev.tieredsmp.integration.IntegrationManager;
import dev.tieredsmp.integration.PlaceholderResolver;
import dev.tieredsmp.integration.UpdateChecker;
import dev.tieredsmp.inventory.InventoryManager;
import dev.tieredsmp.inventory.SqlInventoryRepository;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.player.ConnectionListener;
import dev.tieredsmp.player.PlayerProfile;
import dev.tieredsmp.player.ProfileManager;
import dev.tieredsmp.player.SqlPlayerRepository;
import dev.tieredsmp.playtime.PlaytimeManager;
import dev.tieredsmp.rank.RankFormatter;
import dev.tieredsmp.rank.RankManager;
import dev.tieredsmp.rank.RankNotifier;
import dev.tieredsmp.rank.RankRoller;
import dev.tieredsmp.rank.RankSwapListener;
import dev.tieredsmp.season.SeasonManager;
import dev.tieredsmp.storage.DatabaseManager;
import dev.tieredsmp.storage.MySqlDialect;
import dev.tieredsmp.storage.SettingsRepository;
import dev.tieredsmp.storage.SqlDialect;
import dev.tieredsmp.storage.SqliteDialect;
import dev.tieredsmp.util.MainThread;
import dev.tieredsmp.util.PluginLog;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.random.RandomGenerator;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

/**
 * The entry point. It creates all parts of the plugin, hands every part what it needs and starts them in the right
 * order. When the plugin stops, everything is ended in reverse order. There is no logic of the game in here.
 */
public class TieredSMPPlugin extends JavaPlugin {

    private static final int TICKS_PER_SECOND = 20;
    private static final int DATABASE_TIMEOUT_SECONDS = 30;
    private static final long WATCH_TICKS = 5L * TICKS_PER_SECOND;

    /** What has to be done when the plugin stops, last started first. */
    private final Deque<ShutdownStep> shutdown = new ArrayDeque<>();
    private PluginLog log;
    private PluginServices services;
    private BukkitTask autoSave;
    private BukkitTask configWatcher;

    private record ShutdownStep(String name, Runnable action) {
    }

    @Override
    public void onEnable() {
        long start = System.nanoTime();
        log = new PluginLog(getSLF4JLogger());
        try {
            startUp();
        } catch (ConfigException broken) {
            log.error("config.yml has an error, so TieredSMP stays off. Fix it and restart the server. "
                    + broken.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        } catch (ExecutionException | TimeoutException | RuntimeException failed) {
            if (failed.getCause() instanceof SQLException unreachable) {
                // The details are in the log already.
                log.error("The database cannot be used, so TieredSMP stays off. Check the storage section of config.yml "
                        + "and restart the server. " + unreachable.getMessage());
            } else {
                log.error("TieredSMP could not start and stays off. No data was changed.", failed);
            }
            getServer().getPluginManager().disablePlugin(this);
            return;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        log.info("Ready after " + TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) + " ms. "
                + services.ranks().rankedCount() + " players have a rank.");
    }

    @Override
    public void onDisable() {
        // One failing step must never keep the others from saving their data.
        while (!shutdown.isEmpty()) {
            ShutdownStep step = shutdown.pop();
            try {
                step.action().run();
            } catch (RuntimeException | LinkageError failed) {
                log.error("Stopping \"" + step.name() + "\" failed", failed);
            }
        }
    }

    /**
     * Gives other parts of the server access to the plugin, mainly for tests.
     *
     * @return the services, or {@code null} if the plugin could not start
     */
    public PluginServices services() {
        return services;
    }

    private void startUp() throws ConfigException, ExecutionException, InterruptedException, TimeoutException {
        MainThread mainThread = new MainThread(this);
        Executor background = task -> Bukkit.getScheduler().runTaskAsynchronously(this, task);
        BuildInfo build = BuildInfo.load();

        // ---- Settings and texts
        ConfigManager config = new ConfigManager(getDataPath().resolve("config.yml"), readResource("config.yml"), log,
                background, mainThread);
        config.loadNow();
        MessageService messages = new MessageService(config);
        RankFormatter formatter = new RankFormatter(config, messages);
        ItemFactory items = new ItemFactory(messages);

        // ---- Data. The server does not tick yet while plugins start, so this is the one place that may wait.
        StorageSettings storage = config.current().storage();
        DatabaseManager database = new DatabaseManager(dialectFor(storage), storage.tablePrefix(), log);
        onShutdown("database", database::close);
        waitFor(database.open());
        SettingsRepository settings = new SettingsRepository(database);
        ProfileManager profiles = new ProfileManager(new SqlPlayerRepository(database), mainThread, log);
        onShutdown("player data", profiles::saveForShutdown);

        // ---- Game
        EffectPlayer effects = new EffectPlayer(this, config, profiles);
        RankManager ranks = new RankManager(config, profiles, new RankRoller(RandomGenerator.getDefault()), log);
        ranks.load(waitFor(profiles.loadRanked()));
        BonusManager bonuses = new BonusManager(config, profiles, new NamespacedKey(this, "rank_health"));
        PlaytimeManager playtime = new PlaytimeManager(config, messages);
        InventoryManager inventories = new InventoryManager(this, config, new SqlInventoryRepository(database),
                profiles, bonuses, formatter, messages, items, effects, mainThread);
        onShutdown("extra inventories", inventories::shutdown);
        RankDisplayManager display = new RankDisplayManager(this, config, profiles, formatter, messages);
        onShutdown("rank display", display::shutdown);
        IntegrationManager integrations = new IntegrationManager(this, config, profiles, formatter, log);
        onShutdown("integrations", integrations::disconnect);
        AnimationManager animations = new AnimationManager(this, config, messages, items, formatter, effects, log);
        SeasonManager season = new SeasonManager(this, config, settings, profiles, ranks, formatter, animations,
                messages, effects, integrations::rewards);
        season.load(waitFor(settings.loadAll()));
        onShutdown("season", season::shutdown);
        // Runs before everything above, because ending a slot machine reveals and saves its rank.
        onShutdown("animations", animations::shutdown);

        // ---- Admin tools
        GuiManager gui = new GuiManager(this, config, effects, log);
        onShutdown("menus", gui::closeAll);
        ConfigAdmin configAdmin = new ConfigAdmin(config, messages, log);
        RankAdmin rankAdmin = new RankAdmin(config, ranks, formatter, bonuses, inventories, season, messages);
        Diagnostics diagnostics = new Diagnostics(build, database, profiles, ranks, inventories, animations, season,
                integrations, log);
        services = new PluginServices(config, configAdmin, messages, formatter, items, effects, profiles, ranks,
                rankAdmin, bonuses, season, animations, inventories, playtime, diagnostics, gui, log);

        // ---- Events and commands
        UpdateChecker updates = new UpdateChecker(config, messages, build, log);
        profiles.onReady((player, profile) -> welcome(player, profile, playtime, bonuses, display, season, updates));
        registerEvents(new ConnectionListener(profiles, animations, bonuses, display), bonuses,
                new BonusListener(this, config, profiles, bonuses), new RankNotifier(messages, formatter, effects),
                new RankSwapListener(config, profiles, ranks, formatter, animations, messages, effects,
                        integrations::rewards), inventories, display, new AnimationListener(animations), gui);
        new CommandRegistrar(this, services).registerAll();
        integrations.connect(new PlaceholderResolver(config, profiles, ranks, formatter, bonuses, playtime, season));

        // ---- Running tasks
        config.onChange(this::scheduleTasks);
        updates.check(background);
        // Players are only online here after the plugin was reloaded while the server is running.
        Bukkit.getOnlinePlayers().forEach(profiles::handleJoin);
    }

    /** Everything that happens as soon as the data of a joining player is loaded. */
    private void welcome(Player player, PlayerProfile profile, PlaytimeManager playtime, BonusManager bonuses,
                         RankDisplayManager display, SeasonManager season, UpdateChecker updates) {
        if (profile.isFirstVisit()) {
            playtime.importMinecraftTime(player, profile);
        }
        bonuses.apply(player);
        display.update(player);
        season.handleJoin(profile);
        PluginConfig current = services.settings();
        if (current.integrations().notifyAdmins() && player.hasPermission(current.permissions().admin())) {
            updates.notify(player);
        }
    }

    private void scheduleTasks(PluginConfig config) {
        if (autoSave != null) {
            autoSave.cancel();
        }
        long period = (long) config.general().autoSaveSeconds() * TICKS_PER_SECOND;
        autoSave = Bukkit.getScheduler().runTaskTimer(this, () -> {
            services.profiles().saveChanged();
            services.inventories().saveChanged();
        }, period, period);

        if (configWatcher != null) {
            configWatcher.cancel();
            configWatcher = null;
        }
        if (config.general().watchConfigFile()) {
            configWatcher = Bukkit.getScheduler().runTaskTimerAsynchronously(this, () -> {
                if (services.config().isChangedOnDisk()) {
                    Bukkit.getScheduler().runTask(this,
                            () -> services.configAdmin().reload(Bukkit.getConsoleSender()));
                }
            }, WATCH_TICKS, WATCH_TICKS);
        }
    }

    private SqlDialect dialectFor(StorageSettings storage) {
        return switch (storage.type()) {
            case SQLITE -> new SqliteDialect(getDataPath().resolve(storage.sqliteFile()));
            case MYSQL -> new MySqlDialect(storage.mysql());
        };
    }

    private void registerEvents(Listener... listeners) {
        for (Listener listener : listeners) {
            getServer().getPluginManager().registerEvents(listener, this);
        }
    }

    private void onShutdown(String name, Runnable action) {
        shutdown.push(new ShutdownStep(name, action));
    }

    private static <T> T waitFor(CompletableFuture<T> future)
            throws ExecutionException, InterruptedException, TimeoutException {
        return future.get(DATABASE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    private @NotNull String readResource(String name) {
        try (InputStream in = getResource(name)) {
            if (in == null) {
                throw new IllegalStateException(name + " is missing in the plugin jar");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException failed) {
            throw new CompletionException(failed);
        }
    }
}
