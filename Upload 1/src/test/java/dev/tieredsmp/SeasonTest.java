package dev.tieredsmp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class SeasonTest extends PluginTest {

    /** Longer than the complete show including the time until the lever pulls itself. */
    private static final int WHOLE_SHOW = 900;

    @Test
    void everyPlayerGetsADifferentSpecialRank() {
        List<PlayerMock> players = join(12);
        console("tieredsmp start");
        assertTrue(services().animations().isCeremonyRunning());
        ticks(WHOLE_SHOW);
        assertFalse(services().animations().isCeremonyRunning());
        Set<Integer> ranks = new HashSet<>();
        for (PlayerMock player : players) {
            assertTrue(rank(player) >= 1 && rank(player) <= 40, "rank " + rank(player));
            assertTrue(ranks.add(rank(player)), "rank " + rank(player) + " was dealt twice");
            assertFalse(profile(player).isRankHidden());
            double hearts = services().settings().bonusTable().of(rank(player)).hearts();
            assertEquals(hearts * 2, maxHealth(player), 1e-6);
        }
        assertEquals(1, services().season().number());
        assertTrue(services().season().isRunning());
        assertEquals(0, services().animations().runningCount());
    }

    @Test
    void withMoreThanFortyPlayersTheRestPlaysVanilla() {
        List<PlayerMock> players = join(55);
        console("tieredsmp start");
        ticks(WHOLE_SHOW);
        Set<Integer> special = new HashSet<>();
        Set<Integer> vanilla = new HashSet<>();
        for (PlayerMock player : players) {
            int rank = rank(player);
            assertTrue(rank >= 1 && rank <= 1000);
            assertTrue((rank <= 40 ? special : vanilla).add(rank));
            if (rank > 40) {
                assertEquals(20.0, maxHealth(player));
            }
        }
        assertEquals(40, special.size());
        assertEquals(15, vanilla.size());
    }

    @Test
    void theRankStaysSecretUntilTheReelsStop() {
        PlayerMock player = join("Lucky");
        console("tieredsmp start");
        ticks(60);
        assertTrue(rank(player) > 0);
        assertTrue(profile(player).isRankHidden());
        assertEquals(0, profile(player).visibleRank());
        assertEquals(20.0, maxHealth(player));
        ticks(WHOLE_SHOW);
        assertNotEquals(20.0, maxHealth(player));
    }

    @Test
    void leavingDuringTheShowKeepsTheRank() {
        PlayerMock player = join("Leaver");
        join("Stayer");
        console("tieredsmp start");
        ticks(150);
        int rank = rank(player);
        player.disconnect();
        settle();
        assertEquals("Leaver", services().ranks().holder(rank).orElseThrow().name());
        ticks(WHOLE_SHOW);
        assertFalse(services().animations().isCeremonyRunning());
        player.reconnect();
        waitUntil(() -> services().profiles().of(player).isPresent());
        assertEquals(rank, rank(player));
        assertEquals(services().settings().bonusTable().of(rank).hearts() * 2, maxHealth(player), 1e-6);
    }

    @Test
    void aRunningSeasonIsOnlyWipedAfterConfirmation() {
        join(3);
        console("tieredsmp start");
        ticks(WHOLE_SHOW);
        console("tieredsmp start");
        assertEquals(1, services().season().number());
        console("tieredsmp start confirm");
        assertEquals(2, services().season().number());
    }

    @Test
    void lateJoinersGetARankWithoutBonuses() {
        join("Early");
        console("tieredsmp start");
        ticks(WHOLE_SHOW);
        PlayerMock late = join("Late");
        ticks(5);
        assertTrue(rank(late) > 40, "rank " + rank(late));
        assertEquals(20.0, maxHealth(late));
    }

    @Test
    void aRemovedRankIsNotGivenBackOnTheNextVisit() {
        PlayerMock player = join("Removed");
        console("tieredsmp start");
        ticks(WHOLE_SHOW);
        console("tieredsmp removerank Removed");
        assertEquals(0, rank(player));
        player.disconnect();
        settle();
        player.reconnect();
        waitUntil(() -> services().profiles().of(player).isPresent());
        assertEquals(0, rank(player));
    }

    @Test
    void resetRemovesRanksAndBonuses() {
        List<PlayerMock> players = join(4);
        console("tieredsmp start");
        ticks(WHOLE_SHOW);
        console("tieredsmp reset");
        assertTrue(services().season().isRunning(), "reset needs a confirmation");
        console("tieredsmp reset confirm");
        assertFalse(services().season().isRunning());
        for (PlayerMock player : players) {
            assertEquals(0, rank(player));
            assertEquals(20.0, maxHealth(player));
        }
        assertEquals(0, services().ranks().rankedCount());
    }

    @Test
    void randomizeAndRerollKeepRanksUnique() {
        List<PlayerMock> players = join(20);
        console("tieredsmp start");
        ticks(WHOLE_SHOW);
        console("tieredsmp randomize");
        assertEquals(20, players.stream().map(this::rank).distinct().count());
        console("tieredsmp reroll");
        ticks(WHOLE_SHOW);
        assertEquals(20, players.stream().map(this::rank).distinct().count());
        assertEquals(20, services().ranks().rankedCount());
        console("tieredsmp reroll Player1");
        ticks(WHOLE_SHOW);
        assertEquals(20, players.stream().map(this::rank).distinct().count());
    }
}
