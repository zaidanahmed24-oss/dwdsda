package dev.tieredsmp.rank;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentSkipListMap;
import org.jetbrains.annotations.NotNull;

/**
 * Knows who holds which rank and guarantees that no rank is held twice.
 *
 * <p>It is changed on the main thread only, but may be read from any thread.
 */
public final class RankIndex {

    private final NavigableMap<Integer, UUID> holders = new ConcurrentSkipListMap<>();

    /**
     * Finds the owner of a rank.
     *
     * @param rank the rank
     * @return the owner, or empty if the rank is free
     */
    public @NotNull Optional<UUID> holder(int rank) {
        return Optional.ofNullable(holders.get(rank));
    }

    /**
     * Gives a free rank to a player.
     *
     * @param rank   the rank
     * @param player the new owner
     * @throws IllegalStateException if someone else holds the rank
     */
    public void claim(int rank, @NotNull UUID player) {
        UUID owner = holders.putIfAbsent(rank, player);
        if (owner != null && !owner.equals(player)) {
            throw new IllegalStateException("Rank " + rank + " is already held by " + owner);
        }
    }

    /**
     * Frees a rank.
     *
     * @param rank   the rank
     * @param player the current owner. Nothing happens if someone else holds the rank.
     */
    public void release(int rank, @NotNull UUID player) {
        holders.remove(rank, player);
    }

    /** Frees every rank. */
    public void clear() {
        holders.clear();
    }

    /**
     * Lists free ranks.
     *
     * @param from the best rank to look at
     * @param to   the worst rank to look at
     * @return all free ranks in this range, best first
     */
    public @NotNull List<Integer> free(int from, int to) {
        List<Integer> free = new ArrayList<>();
        for (int rank = from; rank <= to; rank++) {
            if (!holders.containsKey(rank)) {
                free.add(rank);
            }
        }
        return free;
    }

    /**
     * Returns all owners.
     *
     * @return a snapshot of ranks and owners, best rank first
     */
    public @NotNull List<Map.Entry<Integer, UUID>> entries() {
        return List.copyOf(holders.entrySet());
    }

    /**
     * Counts the ranks that are held by someone.
     *
     * @return the number of ranks
     */
    public int size() {
        return holders.size();
    }
}
