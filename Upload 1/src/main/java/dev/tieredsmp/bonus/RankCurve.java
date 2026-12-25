package dev.tieredsmp.bonus;

import java.util.Collections;
import java.util.Map;
import java.util.NavigableMap;
import java.util.OptionalDouble;
import java.util.TreeMap;
import org.jetbrains.annotations.NotNull;

/**
 * A value that changes smoothly with the rank.
 *
 * <p>The config only lists a few ranks, for example rank 10 = 160% and rank 5 = 180%. Every rank in between is filled
 * in on a straight line, so rank 8 gets 168%. Ranks worse than the worst listed rank get nothing at all.
 */
public final class RankCurve {

    private final NavigableMap<Integer, Double> points;

    /**
     * Creates a curve.
     *
     * @param points the listed ranks with their values
     */
    public RankCurve(@NotNull Map<Integer, Double> points) {
        this.points = Collections.unmodifiableNavigableMap(new TreeMap<>(points));
    }

    /**
     * Calculates the value of a rank.
     *
     * @param rank the rank, 1 is the best
     * @return the value, or empty if the rank is worse than every listed rank
     */
    public @NotNull OptionalDouble valueAt(int rank) {
        Map.Entry<Integer, Double> worse = points.ceilingEntry(rank);
        if (worse == null) {
            return OptionalDouble.empty();
        }
        Map.Entry<Integer, Double> better = points.floorEntry(rank);
        if (better == null || better.getKey().equals(worse.getKey())) {
            return OptionalDouble.of(worse.getValue());
        }
        double progress = (rank - better.getKey()) / (double) (worse.getKey() - better.getKey());
        return OptionalDouble.of(better.getValue() + (worse.getValue() - better.getValue()) * progress);
    }

    /**
     * Checks whether a rank is listed itself instead of being filled in.
     *
     * @param rank the rank
     * @return {@code true} if the config has an entry for exactly this rank
     */
    public boolean isListed(int rank) {
        return points.containsKey(rank);
    }

    /**
     * Returns the listed ranks with their values.
     *
     * @return an unmodifiable map, best rank first
     */
    public @NotNull NavigableMap<Integer, Double> points() {
        return points;
    }
}
