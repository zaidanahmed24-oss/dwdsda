package dev.tieredsmp.rank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tieredsmp.config.settings.RankSettings.Distribution;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RankRollerTest {

    private static final List<Integer> SPECIAL = IntStream.rangeClosed(1, 40).boxed().toList();
    private static final List<Integer> VANILLA = IntStream.rangeClosed(41, 1000).boxed().toList();

    private final RandomGenerator random = RandomGeneratorFactory.of("L64X128MixRandom").create(7);
    private final RankRoller roller = new RankRoller(random);

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 5, 39, 40, 41, 100, 300, 999, 1000})
    void everyRankIsDealtOnceAndSpecialRanksGoFirst(int count) {
        Map<Integer, Integer> dealt = roller.roll(players(count), SPECIAL, VANILLA, Distribution.RANDOM);
        assertEquals(count, dealt.size());
        assertEquals(count, new HashSet<>(dealt.values()).size());
        assertEquals(Math.min(count, 40), dealt.values().stream().filter(rank -> rank <= 40).count());
        assertTrue(dealt.values().stream().allMatch(rank -> rank >= 1 && rank <= 1000));
    }

    @Test
    void morePlayersThanRanksLeavesTheRestWithoutARank() {
        Map<Integer, Integer> dealt = roller.roll(players(1200), SPECIAL, VANILLA, Distribution.RANDOM);
        assertEquals(1000, dealt.size());
        assertEquals(1000, new HashSet<>(dealt.values()).size());
    }

    @Test
    void compactDealsTheBestRanksOnly() {
        Map<Integer, Integer> dealt = roller.roll(players(5), SPECIAL, VANILLA, Distribution.COMPACT);
        assertEquals(new HashSet<>(List.of(1, 2, 3, 4, 5)), new HashSet<>(dealt.values()));
    }

    @Test
    void nobodyIsPreferred() {
        // With 80 players and 40 special ranks everyone should get a special rank in about half of all rounds.
        int rounds = 4000;
        Map<Integer, Integer> wins = new HashMap<>();
        Map<Integer, Integer> perRank = new HashMap<>();
        for (int round = 0; round < rounds; round++) {
            roller.roll(players(80), SPECIAL, VANILLA, Distribution.RANDOM).forEach((player, rank) -> {
                if (rank <= 40) {
                    wins.merge(player, 1, Integer::sum);
                }
                if (player == 0) {
                    perRank.merge(rank, 1, Integer::sum);
                }
            });
        }
        assertEquals(80, wins.size());
        wins.forEach((player, count) -> assertEquals(rounds / 2.0, count, rounds * 0.05, "player " + player));
        // Every special rank is equally likely for a single player: 1 in 80.
        for (int rank = 1; rank <= 40; rank++) {
            assertEquals(rounds / 80.0, perRank.getOrDefault(rank, 0), 35.0, "rank " + rank);
        }
    }

    private static List<Integer> players(int count) {
        return IntStream.range(0, count).boxed().toList();
    }
}
