package dev.tieredsmp.admin;

import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.PluginConfig;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.util.PluginLog;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.audience.Audience;
import org.jetbrains.annotations.NotNull;

/** Config changes made by admins, with an answer for the admin. */
public final class ConfigAdmin {

    private final ConfigManager config;
    private final MessageService messages;
    private final PluginLog log;

    /**
     * Creates the actions.
     *
     * @param config   the settings
     * @param messages answers the admin
     * @param log      the logger
     */
    public ConfigAdmin(@NotNull ConfigManager config, @NotNull MessageService messages, @NotNull PluginLog log) {
        this.config = config;
        this.messages = messages;
        this.log = log;
    }

    /**
     * Loads {@code config.yml} again.
     *
     * @param admin gets the answer
     */
    public void reload(@NotNull Audience admin) {
        long start = System.nanoTime();
        PluginConfig old = config.current();
        messages.send(admin, Message.RELOADING);
        config.reload().whenComplete((loaded, error) -> {
            if (error != null) {
                reportFailure(admin, error);
                return;
            }
            messages.send(admin, Message.RELOADED,
                    Tags.text("millis", TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)));
            if (!loaded.storage().equals(old.storage()) || !loaded.integrations().equals(old.integrations())) {
                messages.send(admin, Message.RESTART_NEEDED);
            }
        });
    }

    /**
     * Changes one value of {@code config.yml} and activates it.
     *
     * @param admin gets the answer
     * @param path  the dotted path of the value
     * @param value the new value
     * @return completes with the new settings
     */
    public @NotNull CompletableFuture<PluginConfig> set(@NotNull Audience admin, @NotNull String path,
                                                        @NotNull Object value) {
        return config.edit(document -> document.set(path, value)).whenComplete((loaded, error) -> {
            if (error != null) {
                reportFailure(admin, error);
            } else {
                messages.send(admin, Message.SETTING_SAVED, Tags.text("setting", path), Tags.text("value", value));
            }
        });
    }

    /**
     * Removes one value of {@code config.yml}.
     *
     * @param admin gets an answer if something goes wrong
     * @param path  the dotted path of the value
     */
    public void remove(@NotNull Audience admin, @NotNull String path) {
        config.edit(document -> document.remove(path)).whenComplete((loaded, error) -> {
            if (error != null) {
                reportFailure(admin, error);
            }
        });
    }

    private void reportFailure(Audience admin, Throwable error) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
        log.warn("config.yml was not loaded: " + cause.getMessage());
        messages.send(admin, Message.RELOAD_FAILED, Tags.text("reason", String.valueOf(cause.getMessage())));
    }
}
