package dev.tieredsmp.integration;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.IntegrationSettings;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.util.PluginLog;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Executor;
import net.kyori.adventure.audience.Audience;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Asks GitHub once per start whether there is a newer release. Nothing is ever downloaded or installed. */
public final class UpdateChecker {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final ConfigManager config;
    private final MessageService messages;
    private final BuildInfo build;
    private final PluginLog log;
    private volatile @Nullable String newerVersion;

    /**
     * Creates the checker.
     *
     * @param config   the settings
     * @param messages sends the notice
     * @param build    version and repository of this jar
     * @param log      the logger
     */
    public UpdateChecker(@NotNull ConfigManager config, @NotNull MessageService messages, @NotNull BuildInfo build,
                         @NotNull PluginLog log) {
        this.config = config;
        this.messages = messages;
        this.build = build;
        this.log = log;
    }

    /**
     * Looks for a new version in the background.
     *
     * @param background runs the request
     */
    public void check(@NotNull Executor background) {
        String repository = repository();
        if (config.current().integrations().updateChecker() && !repository.isEmpty()) {
            background.execute(() -> request(repository));
        }
    }

    /**
     * Tells an admin about a new version, if one was found.
     *
     * @param admin who is told
     */
    public void notify(@NotNull Audience admin) {
        String latest = newerVersion;
        if (latest != null) {
            messages.send(admin, Message.UPDATE_AVAILABLE, Tags.text("latest", latest),
                    Tags.text("current", build.version()),
                    Tags.raw("url", "https://github.com/" + repository() + "/releases/latest"));
        }
    }

    private String repository() {
        IntegrationSettings settings = config.current().integrations();
        return settings.updateRepository().isEmpty() ? build.repository() : settings.updateRepository();
    }

    private void request(String repository) {
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("https://api.github.com/repos/" + repository + "/releases/latest"))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "TieredSMP/" + build.version())
                .timeout(TIMEOUT).build();
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()) {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                // 404 simply means that the repository has no release yet.
                log.debug(() -> "Update check: GitHub answered with status " + response.statusCode());
                return;
            }
            readVersion(response.body()).filter(latest -> isNewer(latest, build.version())).ifPresent(latest -> {
                newerVersion = latest;
                log.info("Version " + latest + " is available (installed: " + build.version()
                        + "): https://github.com/" + repository + "/releases/latest");
            });
        } catch (IOException unreachable) {
            log.debug(() -> "Update check failed: " + unreachable);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static Optional<String> readVersion(String json) {
        try {
            JsonElement tag = JsonParser.parseString(json).getAsJsonObject().get("tag_name");
            return tag == null ? Optional.empty() : Optional.of(tag.getAsString().replaceFirst("^v", ""));
        } catch (JsonParseException | IllegalStateException unexpected) {
            return Optional.empty();
        }
    }

    /**
     * Compares two version numbers such as 1.10.0 and 1.9.2.
     *
     * @param candidate the version that may be newer
     * @param installed the installed version
     * @return {@code true} if the candidate is newer
     */
    static boolean isNewer(@NotNull String candidate, @NotNull String installed) {
        int[] left = numbers(candidate);
        int[] right = numbers(installed);
        for (int i = 0; i < Math.max(left.length, right.length); i++) {
            int a = i < left.length ? left[i] : 0;
            int b = i < right.length ? right[i] : 0;
            if (a != b) {
                return a > b;
            }
        }
        return false;
    }

    /** Reads the leading numbers of a version. Everything behind a dash, such as "-SNAPSHOT", is ignored. */
    private static int[] numbers(String version) {
        String[] parts = version.split("-", 2)[0].split("\\.");
        int[] numbers = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            numbers[i] = parts[i].matches("\\d{1,9}") ? Integer.parseInt(parts[i]) : 0;
        }
        return numbers;
    }
}
