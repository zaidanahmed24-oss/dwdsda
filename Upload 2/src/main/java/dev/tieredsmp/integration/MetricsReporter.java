package dev.tieredsmp.integration;

import dev.tieredsmp.config.settings.PluginConfig;
import java.util.function.Supplier;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/** Sends anonymous usage numbers to bStats. Server owners can switch bStats off for all plugins in its own config. */
final class MetricsReporter {

    private final Metrics metrics;

    MetricsReporter(@NotNull JavaPlugin plugin, int pluginId, @NotNull Supplier<PluginConfig> config) {
        this.metrics = new Metrics(plugin, pluginId);
        metrics.addCustomChart(new SimplePie("storage", () -> config.get().storage().type().name()));
        metrics.addCustomChart(new SimplePie("swap_mode", () -> config.get().swap().mode().name()));
        metrics.addCustomChart(new SimplePie("animation_screen", () -> config.get().animation().enabled()
                ? config.get().animation().screen().name() : "OFF"));
    }

    void shutdown() {
        metrics.shutdown();
    }
}
