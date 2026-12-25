package dev.tieredsmp.rank;

import dev.tieredsmp.api.PlayerRankChangeEvent;
import dev.tieredsmp.api.PlayerRankRevealEvent;
import dev.tieredsmp.api.RankChangeCause;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.RankSettings;
import dev.tieredsmp.player.PlayerProfile;
import dev.tieredsmp.player.ProfileManager;
import dev.tieredsmp.util.PluginLog;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The only place that changes ranks.
 *
 * <p>Every operation keeps two promises: each rank has at most one owner, and a change is saved at once. After a change
 * a {@link PlayerRankChangeEvent} is called, which bonuses, name tags and the extra inventory listen to. All methods
 * have to be called on the main thread.
 */
public final class RankManager {

    private final ConfigManager config;
    private final ProfileManager profiles;
    private final RankRoller roller;
    private final PluginLog log;
    private final RankIndex index = new RankIndex();

    /**
     * Creates the manager.
     *
     * @param config   the settings
     * @param profiles player data
     * @param roller   deals random ranks
     * @param log      the logger
     */
    public RankManager(@NotNull ConfigManager config, @NotNull ProfileManager profiles, @NotNull RankRoller roller,
                       @NotNull PluginLog log) {
        this.config = config;
        this.profiles = profiles;
        this.roller = roller;
        this.log = log;
    }

    /**
     * Takes over the ranks from the database. Ranks that are held twice or do not exist any more are repaired.
     *
     * @param ranked everyone with a rank, best rank first
     */
    public void load(@NotNull Collection<PlayerProfile> ranked) {
        index.clear();
        List<PlayerProfile> homeless = new ArrayList<>();
        for (PlayerProfile profile : ranked) {
            if (settings().isValid(profile.rank()) && index.holder(profile.rank()).isEmpty()) {
                index.claim(profile.rank(), profile.uniqueId());
            } else {
                homeless.add(profile);
            }
        }
        for (PlayerProfile profile : homeless) {
            int lost = profile.rank();
            int replacement = randomVanillaRank().orElse(0);
            if (replacement != 0) {
                index.claim(replacement, profile.uniqueId());
            }
            profile.changeRank(replacement, System.currentTimeMillis());
            log.warn("Rank " + lost + " of " + profile.name() + " was taken or does not exist any more. New rank: "
                    + (replacement == 0 ? "none" : replacement) + ".");
        }
        if (!homeless.isEmpty()) {
            profiles.save(homeless);
        }
    }

    /**
     * Finds the owner of a rank.
     *
     * @param rank the rank
     * @return the owner, or empty if the rank is free
     */
    public @NotNull Optional<PlayerProfile> holder(int rank) {
        return index.holder(rank).flatMap(profiles::cached);
    }

    /**
     * Lists everyone with a rank, online or not.
     *
     * @return the players, best rank first
     */
    public @NotNull List<PlayerProfile> ranking() {
        List<PlayerProfile> ranking = new ArrayList<>(index.size());
        index.entries().forEach(entry -> profiles.cached(entry.getValue()).ifPresent(ranking::add));
        return ranking;
    }

    /**
     * Counts the players with a rank.
     *
     * @return the number of players
     */
    public int rankedCount() {
        return index.size();
    }

    /**
     * Gives a player a certain rank. If someone else holds it, the two swap ranks.
     *
     * @param target the player
     * @param rank   the new rank
     * @param cause  why the rank changes
     * @return the previous owner of the rank, or empty if it was free or the player had it already
     */
    public @NotNull Optional<PlayerProfile> assign(@NotNull PlayerProfile target, int rank,
                                                   @NotNull RankChangeCause cause) {
        if (!settings().isValid(rank)) {
            throw new IllegalArgumentException("Rank " + rank + " does not exist");
        }
        if (target.rank() == rank) {
            return Optional.empty();
        }
        Optional<PlayerProfile> owner = holder(rank);
        if (owner.isPresent()) {
            swap(target, owner.get(), cause);
            return owner;
        }
        apply(Map.of(target, rank), cause);
        return Optional.empty();
    }

    /**
     * Swaps the ranks of two players. A player without a rank hands over "no rank".
     *
     * @param first  one player
     * @param second the other player
     * @param cause  why the ranks change
     */
    public void swap(@NotNull PlayerProfile first, @NotNull PlayerProfile second, @NotNull RankChangeCause cause) {
        Map<PlayerProfile, Integer> changes = new LinkedHashMap<>();
        changes.put(first, second.rank());
        changes.put(second, first.rank());
        apply(changes, cause);
    }

    /**
     * Takes a player's rank away.
     *
     * @param target the player
     * @param cause  why the rank changes
     */
    public void remove(@NotNull PlayerProfile target, @NotNull RankChangeCause cause) {
        if (target.hasRank()) {
            apply(Map.of(target, 0), cause);
        }
    }

    /**
     * Deals new random ranks to some players. Ranks of everyone else stay as they are.
     *
     * @param players who takes part
     * @param cause   why the ranks change
     * @return the new rank of every player, 0 for players who got none because all ranks are taken
     */
    public @NotNull Map<PlayerProfile, Integer> deal(@NotNull Collection<PlayerProfile> players,
                                                     @NotNull RankChangeCause cause) {
        // The old ranks of the players go back into the pot first.
        players.forEach(player -> index.release(player.rank(), player.uniqueId()));
        Map<PlayerProfile, Integer> dealt = draw(players);
        apply(dealt, cause);
        return dealt;
    }

    /**
     * Starts from zero: removes all ranks, also of offline players, and deals new ones.
     *
     * @param players who takes part, may be empty to only remove all ranks
     * @param cause   why the ranks change
     * @return the new rank of every player, 0 for players who got none because there are more players than ranks
     */
    public @NotNull Map<PlayerProfile, Integer> dealNewSeason(@NotNull Collection<PlayerProfile> players,
                                                              @NotNull RankChangeCause cause) {
        Map<PlayerProfile, Integer> changes = new LinkedHashMap<>();
        ranking().forEach(profile -> changes.put(profile, 0));
        index.clear();
        Map<PlayerProfile, Integer> dealt = draw(players);
        changes.putAll(dealt);

        List<PlayerRankChangeEvent> events = changeRanks(changes, cause);
        profiles.saveNewSeason(List.copyOf(changes.keySet()));
        events.forEach(Bukkit.getPluginManager()::callEvent);
        return dealt;
    }

    /**
     * Shows a rank that was kept secret during the slot machine animation.
     *
     * @param player  the player
     * @param profile the player's data
     */
    public void reveal(@NotNull Player player, @NotNull PlayerProfile profile) {
        if (profile.isRankHidden()) {
            profile.setRankHidden(false);
            Bukkit.getPluginManager().callEvent(new PlayerRankRevealEvent(player, profile.rank()));
        }
    }

    /**
     * Picks a free rank without bonuses.
     *
     * @return the rank, or empty if all of them are taken
     */
    public @NotNull OptionalInt randomVanillaRank() {
        List<Integer> free = index.free(settings().specialRanks() + 1, settings().maxRank());
        return free.isEmpty() ? OptionalInt.empty() : OptionalInt.of(roller.pick(free));
    }

    private Map<PlayerProfile, Integer> draw(Collection<PlayerProfile> players) {
        RankSettings settings = settings();
        Map<PlayerProfile, Integer> dealt = new LinkedHashMap<>(roller.roll(players,
                index.free(1, settings.specialRanks()), index.free(settings.specialRanks() + 1, settings.maxRank()),
                settings.distribution()));
        players.forEach(player -> dealt.putIfAbsent(player, 0));
        return dealt;
    }

    private void apply(Map<PlayerProfile, Integer> changes, RankChangeCause cause) {
        List<PlayerRankChangeEvent> events = changeRanks(changes, cause);
        profiles.save(List.copyOf(changes.keySet()));
        events.forEach(Bukkit.getPluginManager()::callEvent);
    }

    /** Frees all old ranks before claiming the new ones, so swaps never collide. */
    private List<PlayerRankChangeEvent> changeRanks(Map<PlayerProfile, Integer> changes, RankChangeCause cause) {
        long now = System.currentTimeMillis();
        changes.keySet().forEach(profile -> index.release(profile.rank(), profile.uniqueId()));
        List<PlayerRankChangeEvent> events = new ArrayList<>(changes.size());
        changes.forEach((profile, rank) -> {
            int oldRank = profile.rank();
            if (rank != 0) {
                index.claim(rank, profile.uniqueId());
            }
            profile.changeRank(rank, now);
            events.add(new PlayerRankChangeEvent(profile.uniqueId(), profile.name(), oldRank, rank, cause,
                    profile.isRankHidden()));
            log.debug(() -> profile.name() + ": rank " + oldRank + " -> " + rank + " (" + cause + ")");
        });
        return events;
    }

    private RankSettings settings() {
        return config.current().ranks();
    }
}
