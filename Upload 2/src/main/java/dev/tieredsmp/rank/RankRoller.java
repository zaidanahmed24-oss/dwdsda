package dev.tieredsmp.rank;

import dev.tieredsmp.config.settings.RankSettings;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.jetbrains.annotations.NotNull;

/**
 * Deals random ranks.
 *
 * <p>Special ranks go first: with 40 or fewer players everyone gets one, and the special ranks nobody drew stay unused.
 * With more players all special ranks are dealt and everyone else gets a random rank without bonuses.
 */
public final class RankRoller {

    private final RandomGenerator random;

    /**
     * Creates the roller.
     *
     * @param random source of randomness
     */
    public RankRoller(@NotNull RandomGenerator random) {
        this.random = random;
    }

    /**
     * Deals one rank to every player. No rank is dealt twice.
     *
     * @param players     who takes part
     * @param freeSpecial special ranks that can be dealt, best first
     * @param freeVanilla other ranks that can be dealt
     * @param mode        how special ranks are chosen when there are more ranks than players
     * @param <P>         type of the players
     * @return the rank of every player. Players are missing if there were not enough free ranks.
     */
    public <P> @NotNull Map<P, Integer> roll(@NotNull Collection<P> players, @NotNull List<Integer> freeSpecial,
                                             @NotNull List<Integer> freeVanilla,
                                             @NotNull RankSettings.Distribution mode) {
        List<Integer> special = new ArrayList<>(freeSpecial);
        if (mode == RankSettings.Distribution.COMPACT && special.size() > players.size()) {
            special = new ArrayList<>(special.subList(0, players.size()));
        }
        Collections.shuffle(special, random);
        List<Integer> vanilla = new ArrayList<>(freeVanilla);
        Collections.shuffle(vanilla, random);

        // The players are shuffled too. Otherwise the first 40 to join would always get the special ranks.
        List<P> order = new ArrayList<>(players);
        Collections.shuffle(order, random);

        Map<P, Integer> result = new LinkedHashMap<>();
        for (P player : order) {
            List<Integer> source = !special.isEmpty() ? special : vanilla;
            if (source.isEmpty()) {
                break;
            }
            result.put(player, source.removeLast());
        }
        return result;
    }

    /**
     * Picks one of several ranks.
     *
     * @param ranks the ranks, not empty
     * @return one of them
     */
    public int pick(@NotNull List<Integer> ranks) {
        return ranks.get(random.nextInt(ranks.size()));
    }
}
