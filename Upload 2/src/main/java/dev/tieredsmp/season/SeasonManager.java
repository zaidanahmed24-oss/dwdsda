package dev.tieredsmp.season;

import dev.tieredsmp.animation.AnimationManager;
import dev.tieredsmp.api.RankChangeCause;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.AnimationSettings;
import dev.tieredsmp.effect.EffectPlayer;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.integration.RewardService;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerProfile;
import dev.tieredsmp.player.ProfileManager;
import dev.tieredsmp.rank.RankFormatter;
import dev.tieredsmp.rank.RankManager;
import dev.tieredsmp.rank.RankTier;
import dev.tieredsmp.storage.SettingsRepository;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Starts and ends seasons and deals the ranks, with or without the slot machine. */
public final class SeasonManager {

    private static final String NUMBER_KEY = "season.number";
    private static final String RUNNING_KEY = "season.running";
    private static final String STARTED_KEY = "season.started-at";
    private static final long FINALE_TICKS = 120L;

    private final Plugin plugin;
    private final ConfigManager config;
    private final SettingsRepository storage;
    private final ProfileManager profiles;
    private final RankManager ranks;
    private final RankFormatter formatter;
    private final AnimationManager animations;
    private final MessageService messages;
    private final EffectPlayer effects;
    private final Supplier<RewardService> rewards;

    private int number;
    private boolean running;
    private long startedAt;
    private @Nullable BossBar finaleBar;

    /**
     * Creates the manager.
     *
     * @param plugin     owner of delayed tasks
     * @param config     the settings
     * @param storage    stores the season
     * @param profiles   player data
     * @param ranks      changes ranks
     * @param formatter  writes ranks
     * @param animations runs the slot machines
     * @param messages   sends messages
     * @param effects    plays sounds
     * @param rewards    pays money
     */
    public SeasonManager(@NotNull Plugin plugin, @NotNull ConfigManager config, @NotNull SettingsRepository storage,
                         @NotNull ProfileManager profiles, @NotNull RankManager ranks,
                         @NotNull RankFormatter formatter, @NotNull AnimationManager animations,
                         @NotNull MessageService messages, @NotNull EffectPlayer effects,
                         @NotNull Supplier<RewardService> rewards) {
        this.plugin = plugin;
        this.config = config;
        this.storage = storage;
        this.profiles = profiles;
        this.ranks = ranks;
        this.formatter = formatter;
        this.animations = animations;
        this.messages = messages;
        this.effects = effects;
        this.rewards = rewards;
    }

    /**
     * Takes over the stored season.
     *
     * @param stored all stored settings
     */
    public void load(@NotNull Map<String, String> stored) {
        number = Integer.parseInt(stored.getOrDefault(NUMBER_KEY, "0"));
        running = Boolean.parseBoolean(stored.getOrDefault(RUNNING_KEY, "false"));
        startedAt = Long.parseLong(stored.getOrDefault(STARTED_KEY, "0"));
    }

    /**
     * Returns the number of the season.
     *
     * @return the current or last season, 0 before the first one
     */
    public int number() {
        return number;
    }

    /**
     * Checks whether a season is running.
     *
     * @return {@code true} between start and reset
     */
    public boolean isRunning() {
        return running;
    }

    /**
     * Starts a new season: every rank is wiped and everyone online gets a new one from the slot machine.
     *
     * @param initiator gets the reason if the season cannot start
     * @param confirmed whether wiping a running season was confirmed
     * @return {@code true} if the season started
     */
    public boolean start(@NotNull Audience initiator, boolean confirmed) {
        if (isBusy(initiator)) {
            return false;
        }
        if (running && !confirmed) {
            messages.send(initiator, Message.SEASON_ALREADY_RUNNING, Tags.text("season", number));
            return false;
        }
        Map<PlayerProfile, Player> players = onlinePlayers(Bukkit.getOnlinePlayers());
        if (players.isEmpty()) {
            messages.send(initiator, Message.SEASON_NOBODY_ONLINE);
            return false;
        }
        number++;
        running = true;
        messages.broadcast(Message.SEASON_STARTED, Tags.text("season", number));
        boolean animated = config.current().animation().enabled();
        players.keySet().forEach(profile -> profile.setRankHidden(animated));
        Map<PlayerProfile, Integer> dealt = ranks.dealNewSeason(players.keySet(), RankChangeCause.SEASON_START);
        // Players whose last rank change was not later than this did not take part in the season yet.
        startedAt = System.currentTimeMillis();
        store();
        present(initiator, players, dealt, animated, true);
        return true;
    }

    /**
     * Deals new random ranks to players with the slot machine. Everyone else keeps their rank.
     *
     * @param initiator gets a confirmation or the reason why it is not possible
     * @param targets   who takes part
     * @return {@code true} if the machines started
     */
    public boolean reroll(@NotNull Audience initiator, @NotNull Collection<? extends Player> targets) {
        Map<PlayerProfile, Player> players = onlinePlayers(targets);
        if (isBusy(initiator) || isEmpty(initiator, players)) {
            return false;
        }
        if (players.size() == 1) {
            messages.send(initiator, Message.SEASON_REROLLING_ONE,
                    Tags.text("player", players.keySet().iterator().next().name()));
        } else {
            messages.send(initiator, Message.SEASON_REROLLING, Tags.text("count", players.size()));
        }
        boolean animated = config.current().animation().enabled();
        players.keySet().forEach(profile -> profile.setRankHidden(animated));
        Map<PlayerProfile, Integer> dealt = ranks.deal(players.keySet(), RankChangeCause.REROLL);
        present(initiator, players, dealt, animated, players.size() > 1);
        return true;
    }

    /**
     * Deals new random ranks to everyone online at once, without any animation.
     *
     * @param initiator gets a confirmation or the reason why it is not possible
     * @return {@code true} if ranks were dealt
     */
    public boolean randomize(@NotNull Audience initiator) {
        Map<PlayerProfile, Player> players = onlinePlayers(Bukkit.getOnlinePlayers());
        if (isBusy(initiator) || isEmpty(initiator, players)) {
            return false;
        }
        reportMissing(initiator, ranks.deal(players.keySet(), RankChangeCause.REROLL));
        messages.send(initiator, Message.SEASON_RANDOMIZED, Tags.text("count", players.size()));
        return true;
    }

    /**
     * Removes all ranks and ends the season. Playtime, statistics and extra inventories stay.
     *
     * @param initiator gets a confirmation or the reason why it is not possible
     * @param confirmed whether the reset was confirmed
     * @return {@code true} if everything was reset
     */
    public boolean reset(@NotNull Audience initiator, boolean confirmed) {
        if (isBusy(initiator)) {
            return false;
        }
        if (!confirmed) {
            messages.send(initiator, Message.SEASON_RESET_CONFIRM);
            return false;
        }
        running = false;
        ranks.dealNewSeason(List.of(), RankChangeCause.RESET);
        store();
        messages.send(initiator, Message.SEASON_RESET);
        return true;
    }

    /**
     * Gives a rank without bonuses to a player who joins for the first time during the season.
     *
     * @param profile the player
     */
    public void handleJoin(@NotNull PlayerProfile profile) {
        // An admin may have removed the rank during the season on purpose. That is a later change and is respected.
        if (running && config.current().ranks().lateJoinersGetVanillaRank() && !profile.hasRank()
                && profile.lastRankChange() <= startedAt) {
            ranks.randomVanillaRank().ifPresent(rank -> ranks.assign(profile, rank, RankChangeCause.LATE_JOIN));
        }
    }

    /** Removes the boss bar of the finale. Called while the plugin is stopping. */
    public void shutdown() {
        hideFinale();
    }

    private boolean isBusy(Audience initiator) {
        if (animations.isCeremonyRunning()) {
            messages.send(initiator, Message.SEASON_STILL_SPINNING);
            return true;
        }
        return false;
    }

    private boolean isEmpty(Audience initiator, Map<PlayerProfile, Player> players) {
        if (players.isEmpty()) {
            messages.send(initiator, Message.SEASON_NOBODY_ONLINE);
        }
        return players.isEmpty();
    }

    /** Players whose data is still loading are left out. They get a rank as late joiners a moment later. */
    private Map<PlayerProfile, Player> onlinePlayers(Collection<? extends Player> players) {
        Map<PlayerProfile, Player> online = new LinkedHashMap<>();
        players.forEach(player -> profiles.of(player).ifPresent(profile -> online.put(profile, player)));
        return online;
    }

    private void present(Audience initiator, Map<PlayerProfile, Player> players, Map<PlayerProfile, Integer> dealt,
                         boolean animated, boolean withSummary) {
        reportMissing(initiator, dealt);
        Map<Player, Integer> machines = new LinkedHashMap<>();
        dealt.forEach((profile, rank) -> {
            Player player = players.get(profile);
            if (rank == 0) {
                ranks.reveal(player, profile);
            } else {
                machines.put(player, rank);
            }
        });
        Runnable end = withSummary ? this::showSummary : () -> { };
        if (animated) {
            animations.startCeremony(machines, number, this::reveal, end);
        } else {
            machines.forEach((player, rank) -> {
                animations.showResult(player, rank);
                reveal(player);
            });
            end.run();
        }
    }

    private void reportMissing(Audience initiator, Map<PlayerProfile, Integer> dealt) {
        long missing = dealt.values().stream().filter(rank -> rank == 0).count();
        if (missing > 0) {
            messages.send(initiator, Message.SEASON_OUT_OF_RANKS, Tags.text("count", missing),
                    Tags.text("max", config.current().ranks().maxRank()));
        }
    }

    /** Runs when a player's machine stops. */
    private void reveal(Player player) {
        profiles.of(player).ifPresent(profile -> {
            int rank = profile.rank();
            boolean wasHidden = profile.isRankHidden();
            ranks.reveal(player, profile);
            if (wasHidden) {
                messages.send(player, Message.RANK_NOW, formatter.tags(rank));
            }
            RankTier tier = formatter.tier(rank);
            if (tier != null) {
                if (tier.announce()) {
                    messages.broadcast(Message.SEASON_ANNOUNCE, Tags.text("player", profile.name()),
                            formatter.tags(rank));
                }
                rewards.get().pay(player, tier.rollReward());
            }
        });
    }

    private void showSummary() {
        AnimationSettings settings = config.current().animation();
        List<PlayerProfile> best = ranks.ranking().stream().filter(PlayerProfile::isOnline)
                .limit(settings.summarySize()).toList();
        if (!best.isEmpty()) {
            messages.broadcast(Message.SEASON_SUMMARY_HEADER, Tags.text("season", number));
            best.forEach(profile -> messages.broadcast(Message.SEASON_SUMMARY_ENTRY,
                    formatter.tags(profile.rank()), Tags.text("player", profile.name())));
            messages.broadcast(Message.SEASON_SUMMARY_FOOTER, Tags.text("season", number));
        }
        effects.playToEveryone(SoundCue.FINALE);
        if (settings.bossBar().enabled()) {
            hideFinale();
            BossBar bar = BossBar.bossBar(messages.get(Message.MACHINE_BAR_FINALE, Tags.text("season", number)), 1.0f,
                    settings.bossBar().finale(), settings.bossBar().style());
            finaleBar = bar;
            Audience.audience(Bukkit.getOnlinePlayers()).showBossBar(bar);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (finaleBar == bar) {
                    hideFinale();
                }
            }, FINALE_TICKS);
        }
    }

    private void hideFinale() {
        if (finaleBar != null) {
            Audience.audience(Bukkit.getOnlinePlayers()).hideBossBar(finaleBar);
            finaleBar = null;
        }
    }

    private void store() {
        storage.save(Map.of(NUMBER_KEY, Integer.toString(number), RUNNING_KEY, Boolean.toString(running), STARTED_KEY,
                Long.toString(startedAt)));
    }
}
