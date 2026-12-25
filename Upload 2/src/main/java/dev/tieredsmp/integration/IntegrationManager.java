package dev.tieredsmp.integration;

import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.IntegrationSettings;
import dev.tieredsmp.player.ProfileManager;
import dev.tieredsmp.rank.RankFormatter;
import dev.tieredsmp.util.PluginLog;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/**
 * Connects the plugin with other plugins, if they are installed.
 *
 * <p>Classes that use the API of another plugin are only touched after a check that the plugin is there. A broken or
 * outdated plugin on the other side must never stop TieredSMP, so every connection is made on its own.
 */
public final class IntegrationManager {

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final ProfileManager profiles;
    private final RankFormatter formatter;
    private final PluginLog log;
    private final List<String> active = new ArrayList<>();
    private final List<Runnable> disconnects = new ArrayList<>();
    private RewardService rewards = RewardService.NONE;

    /**
     * Creates the manager.
     *
     * @param plugin    this plugin
     * @param config    the settings
     * @param profiles  player data
     * @param formatter writes ranks
     * @param log       the logger
     */
    public IntegrationManager(@NotNull JavaPlugin plugin, @NotNull ConfigManager config,
                              @NotNull ProfileManager profiles, @NotNull RankFormatter formatter,
                              @NotNull PluginLog log) {
        this.plugin = plugin;
        this.config = config;
        this.profiles = profiles;
        this.formatter = formatter;
        this.log = log;
    }

    /**
     * Connects everything that is installed and switched on.
     *
     * @param placeholders calculates placeholders
     */
    public void connect(@NotNull PlaceholderResolver placeholders) {
        IntegrationSettings settings = config.current().integrations();
        if (settings.placeholderApi()) {
            connect("PlaceholderAPI", other -> connectPlaceholders(placeholders));
        }
        if (settings.luckPerms()) {
            connect("LuckPerms", other -> connectLuckPerms());
        }
        if (settings.vault()) {
            // Economy plugins may start after this one. In the first tick all of them are ready.
            Bukkit.getScheduler().runTask(plugin, () -> connect("Vault", this::connectVault));
        }
        if (settings.metrics() && settings.bStatsPluginId() > 0) {
            attempt("bStats", () -> {
                MetricsReporter metrics = new MetricsReporter(plugin, settings.bStatsPluginId(), config::current);
                disconnects.add(metrics::shutdown);
                return true;
            });
        }
    }

    /** Ends all connections. Called while the plugin is stopping. */
    public void disconnect() {
        for (Runnable disconnect : disconnects) {
            try {
                disconnect.run();
            } catch (RuntimeException | LinkageError failed) {
                log.debug(() -> "Ending a connection failed: " + failed);
            }
        }
        disconnects.clear();
        active.clear();
        rewards = RewardService.NONE;
    }

    /**
     * Returns the active connections.
     *
     * @return the names of the connected plugins
     */
    public @NotNull List<String> active() {
        return List.copyOf(active);
    }

    /**
     * Returns the service that pays money.
     *
     * @return the service, {@link RewardService#NONE} without an economy
     */
    public @NotNull RewardService rewards() {
        return rewards;
    }

    @FunctionalInterface
    private interface Connector {
        /** Returns {@code false} if the plugin is there but cannot be used. */
        boolean connect(Plugin other);
    }

    @FunctionalInterface
    private interface Attempt {
        boolean run();
    }

    private void connect(String name, Connector connector) {
        Plugin other = Bukkit.getPluginManager().getPlugin(name);
        if (other != null && other.isEnabled()) {
            attempt(name, () -> connector.connect(other));
        }
    }

    private void attempt(String name, Attempt action) {
        try {
            if (action.run()) {
                active.add(name);
                log.info("Connected to " + name + ".");
            }
        } catch (RuntimeException | LinkageError failed) {
            log.error("Could not connect to " + name + ". Everything else keeps working.", failed);
        }
    }

    private boolean connectPlaceholders(PlaceholderResolver placeholders) {
        String version = plugin.getPluginMeta().getVersion();
        TieredPlaceholderExpansion expansion = new TieredPlaceholderExpansion(placeholders, version);
        if (!expansion.register()) {
            return false;
        }
        disconnects.add(expansion::unregister);
        return true;
    }

    private boolean connectLuckPerms() {
        LuckPermsContexts contexts = new LuckPermsContexts(config, profiles, formatter);
        contexts.register();
        Bukkit.getPluginManager().registerEvents(contexts, plugin);
        disconnects.add(() -> {
            contexts.unregister();
            HandlerList.unregisterAll(contexts);
        });
        return true;
    }

    private boolean connectVault(Plugin vault) {
        rewards = VaultRewards.connect(vault, log).orElse(RewardService.NONE);
        if (rewards == RewardService.NONE) {
            log.info("Vault is installed, but no economy plugin. Rewards are switched off.");
            return false;
        }
        return true;
    }
}
