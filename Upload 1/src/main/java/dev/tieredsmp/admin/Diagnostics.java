package dev.tieredsmp.admin;

import dev.tieredsmp.animation.AnimationManager;
import dev.tieredsmp.integration.BuildInfo;
import dev.tieredsmp.integration.IntegrationManager;
import dev.tieredsmp.inventory.InventoryManager;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.ProfileManager;
import dev.tieredsmp.rank.RankManager;
import dev.tieredsmp.season.SeasonManager;
import dev.tieredsmp.storage.DatabaseManager;
import dev.tieredsmp.util.Numbers;
import dev.tieredsmp.util.PluginLog;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

/** Collects the numbers shown by {@code /tieredsmp debug} and the debug menu. */
public final class Diagnostics {

    private static final long BYTES_PER_MEGABYTE = 1024L * 1024L;

    private final BuildInfo build;
    private final DatabaseManager database;
    private final ProfileManager profiles;
    private final RankManager ranks;
    private final InventoryManager inventories;
    private final AnimationManager animations;
    private final SeasonManager season;
    private final IntegrationManager integrations;
    private final PluginLog log;

    /**
     * Creates the diagnostics.
     *
     * @param build        version of the plugin
     * @param database     the database
     * @param profiles     player data
     * @param ranks        ranks
     * @param inventories  extra inventories
     * @param animations   slot machines
     * @param season       the season
     * @param integrations other plugins
     * @param log          counts errors
     */
    public Diagnostics(@NotNull BuildInfo build, @NotNull DatabaseManager database, @NotNull ProfileManager profiles,
                       @NotNull RankManager ranks, @NotNull InventoryManager inventories,
                       @NotNull AnimationManager animations, @NotNull SeasonManager season,
                       @NotNull IntegrationManager integrations, @NotNull PluginLog log) {
        this.build = build;
        this.database = database;
        this.profiles = profiles;
        this.ranks = ranks;
        this.inventories = inventories;
        this.animations = animations;
        this.season = season;
        this.integrations = integrations;
        this.log = log;
    }

    /**
     * Returns the version of the plugin.
     *
     * @return the version number
     */
    public @NotNull String version() {
        return build.version();
    }

    /**
     * Collects the current numbers.
     *
     * @return the placeholders used by the debug texts
     */
    public @NotNull TagResolver tags() {
        Runtime runtime = Runtime.getRuntime();
        long usedMemory = (runtime.totalMemory() - runtime.freeMemory()) / BYTES_PER_MEGABYTE;
        long maxMemory = runtime.maxMemory() / BYTES_PER_MEGABYTE;
        List<String> hooks = integrations.active();
        return TagResolver.resolver(
                Tags.text("version", build.version()),
                Tags.text("commit", build.commit()),
                Tags.text("server", Bukkit.getName() + " " + Bukkit.getMinecraftVersion()),
                Tags.text("season", season.number()),
                Tags.text("running", season.isRunning() ? "yes" : "no"),
                Tags.text("machines", animations.runningCount()),
                Tags.text("ranked", ranks.rankedCount()),
                Tags.text("profiles", profiles.loaded().size()),
                Tags.text("einv", inventories.loadedCount()),
                Tags.text("database", database.dialect().describe()),
                Tags.text("queue", database.queuedTasks()),
                Tags.text("write_millis", Numbers.trim(database.lastWriteMillis())),
                Tags.text("errors", log.errorCount()),
                Tags.text("tps", Numbers.trim(Math.min(20.0, Bukkit.getTPS()[0]))),
                Tags.text("mspt", Numbers.trim(Bukkit.getAverageTickTime())),
                Tags.text("memory", usedMemory + " / " + maxMemory + " MB"),
                Tags.text("hooks", hooks.isEmpty() ? "none" : String.join(", ", hooks)));
    }
}
