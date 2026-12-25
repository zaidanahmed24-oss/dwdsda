package dev.tieredsmp.animation;

import dev.tieredsmp.animation.machine.MachineAssets;
import dev.tieredsmp.animation.machine.SlotMachineSession;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.PluginConfig;
import dev.tieredsmp.effect.EffectPlayer;
import dev.tieredsmp.effect.ParticleCue;
import dev.tieredsmp.effect.SoundEffect;
import dev.tieredsmp.gui.ItemFactory;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.rank.RankFormatter;
import dev.tieredsmp.rank.RankTier;
import dev.tieredsmp.util.PluginLog;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Runs all animations.
 *
 * <p>There is a single repeating task for all players, and it only exists while something is animated. Every player has
 * at most one animation at a time.
 */
public final class AnimationManager {

    /** Opening a machine is the most expensive step, so in big ceremonies only this many start in the same tick. */
    private static final int STARTS_PER_TICK = 10;

    private final Plugin plugin;
    private final MessageService messages;
    private final ItemFactory items;
    private final RankFormatter formatter;
    private final EffectPlayer effects;
    private final PluginLog log;
    private final Map<UUID, PlayerAnimation> running = new LinkedHashMap<>();

    /** Players of the current ceremony whose machine is still running. */
    private final Set<UUID> ceremony = new HashSet<>();
    private @Nullable Runnable whenCeremonyEnds;

    private @Nullable BukkitTask task;
    private MachineAssets assets;

    /**
     * Creates the manager.
     *
     * @param plugin    owner of the repeating task
     * @param config    the settings
     * @param messages  formats texts
     * @param items     creates items
     * @param formatter writes ranks and bonuses
     * @param effects   plays sounds and particles
     * @param log       the logger
     */
    public AnimationManager(@NotNull Plugin plugin, @NotNull ConfigManager config, @NotNull MessageService messages,
                            @NotNull ItemFactory items, @NotNull RankFormatter formatter,
                            @NotNull EffectPlayer effects, @NotNull PluginLog log) {
        this.plugin = plugin;
        this.messages = messages;
        this.items = items;
        this.formatter = formatter;
        this.effects = effects;
        this.log = log;
        // Machines that are running right now keep their old assets and finish with the old settings.
        config.onChange(changed -> assets = new MachineAssets(changed, items, messages));
    }

    /**
     * Starts a slot machine for many players at once. With hundreds of players the last machines start a moment later
     * than the first ones, which keeps the server free of lag spikes.
     *
     * @param ranks    the rank each player's machine stops on
     * @param season   number of the season, shown in the intro
     * @param onReveal runs for every player at the moment the player's rank becomes known
     * @param onEnd    runs once after the last machine has finished
     */
    public void startCeremony(@NotNull Map<Player, Integer> ranks, int season, @NotNull Consumer<Player> onReveal,
                              @NotNull Runnable onEnd) {
        boolean shared = ranks.size() <= assets.config().animation().sharedParticlesLimit();
        whenCeremonyEnds = onEnd;
        ranks.forEach((player, rank) -> {
            int delay = ceremony.size() / STARTS_PER_TICK;
            start(new SlotMachineSession(player, tools(),
                    new SlotMachineSession.Spin(rank, season, true, shared, delay, () -> onReveal.accept(player))));
            ceremony.add(player.getUniqueId());
        });
        endCeremonyIfDone();
    }

    /**
     * Shows a slot machine that changes nothing.
     *
     * @param player who sees it
     * @param rank   the rank the machine stops on
     * @param season number of the season
     */
    public void preview(@NotNull Player player, int rank, int season) {
        start(new SlotMachineSession(player, tools(),
                new SlotMachineSession.Spin(rank, season, false, true, 0, () -> { })));
    }

    /**
     * Shows a rank with a short title. Used when the slot machine is switched off.
     *
     * @param player who sees it
     * @param rank   the rank
     */
    public void showResult(@NotNull Player player, int rank) {
        PluginConfig config = assets.config();
        boolean special = config.ranks().isSpecial(rank);
        RankTier tier = formatter.tier(rank);
        Component subtitle = messages.get(special ? Message.MACHINE_RESULT_SUBTITLE
                : Message.MACHINE_RESULT_SUBTITLE_VANILLA, formatter.tags(rank),
                formatter.tags(config.bonusTable().of(rank)));
        start(new RankTitleAnimation(player, effects, new RankTitleAnimation.Content(formatter.rank(rank), subtitle,
                formatter.color(rank), config.ranks().maxRank(),
                tier == null ? SoundEffect.SILENT : tier.win().sounds(),
                special ? ParticleCue.WIN_BURST : ParticleCue.VANILLA_PUFF, special)));
    }

    /**
     * Starts any other animation. A running animation of the same player is finished first.
     *
     * @param animation the animation
     */
    public void start(@NotNull PlayerAnimation animation) {
        UUID id = animation.player().getUniqueId();
        finish(id);
        running.put(id, animation);
        if (task == null) {
            task = Bukkit.getScheduler().runTaskTimer(plugin, this::tickAll, 1L, 1L);
        }
    }

    /**
     * Checks whether slot machines of a ceremony are still running.
     *
     * @return {@code true} until the last machine has finished
     */
    public boolean isCeremonyRunning() {
        return !ceremony.isEmpty();
    }

    /**
     * Counts the running animations.
     *
     * @return the number of animations
     */
    public int runningCount() {
        return running.size();
    }

    /**
     * Returns the slot machine of a player.
     *
     * @param player the player
     * @return the machine, or empty if none is running
     */
    public @NotNull Optional<SlotMachineSession> machineOf(@NotNull Player player) {
        return running.get(player.getUniqueId()) instanceof SlotMachineSession machine ? Optional.of(machine)
                : Optional.empty();
    }

    /**
     * Checks whether a player must not take damage because of a running animation.
     *
     * @param player the player
     * @return {@code true} if damage is prevented
     */
    public boolean isProtected(@NotNull Player player) {
        PlayerAnimation animation = running.get(player.getUniqueId());
        return animation != null && animation.protectsPlayer();
    }

    /**
     * Finishes the animation of a player who left.
     *
     * @param player the player
     */
    public void handleQuit(@NotNull Player player) {
        finish(player.getUniqueId());
    }

    /** Finishes everything at once. Called while the plugin is stopping. */
    public void shutdown() {
        whenCeremonyEnds = null;
        List.copyOf(running.keySet()).forEach(this::finish);
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tickAll() {
        // A copy, because an animation may start or stop other animations.
        for (Map.Entry<UUID, PlayerAnimation> entry : List.copyOf(running.entrySet())) {
            PlayerAnimation animation = entry.getValue();
            if (running.get(entry.getKey()) != animation) {
                continue;
            }
            boolean alive;
            try {
                alive = animation.tick();
            } catch (RuntimeException broken) {
                log.error("The animation of " + animation.player().getName() + " failed and was ended", broken);
                finish(entry.getKey());
                continue;
            }
            if (!alive && running.remove(entry.getKey(), animation)) {
                leaveCeremony(entry.getKey());
            }
        }
        if (running.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    private void finish(UUID id) {
        PlayerAnimation animation = running.remove(id);
        if (animation == null) {
            return;
        }
        try {
            animation.finishNow();
        } catch (RuntimeException broken) {
            log.error("Ending the animation of " + animation.player().getName() + " failed", broken);
        }
        leaveCeremony(id);
    }

    private void leaveCeremony(UUID id) {
        if (ceremony.remove(id)) {
            endCeremonyIfDone();
        }
    }

    private void endCeremonyIfDone() {
        if (ceremony.isEmpty() && whenCeremonyEnds != null) {
            Runnable action = whenCeremonyEnds;
            whenCeremonyEnds = null;
            action.run();
        }
    }

    private SlotMachineSession.Tools tools() {
        return new SlotMachineSession.Tools(assets, messages, items, formatter, effects);
    }
}
