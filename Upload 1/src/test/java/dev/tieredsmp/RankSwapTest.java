package dev.tieredsmp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tieredsmp.api.RankSwapEvent;
import java.util.List;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class RankSwapTest extends PluginTest {

    private PlayerMock killer;
    private PlayerMock victim;

    @BeforeEach
    void joinFighters() {
        killer = join("Killer");
        victim = join("Victim");
    }

    @Test
    void aVanillaPlayerStealsASpecialRank() {
        giveRank(killer, 500);
        giveRank(victim, 12);
        chat(killer);
        kill();
        assertRanks(12, 500);
        assertTrue(chat(killer).contains("Rank Swap!\n  Killer stole Rank #12 from Victim!"));
        assertEquals(hearts(12), maxHealth(killer), 1e-6);
        assertEquals(20.0, maxHealth(victim), 1e-6);
    }

    @Test
    void twoSpecialRanksAreSwappedToo() {
        giveRank(killer, 18);
        giveRank(victim, 5);
        kill();
        assertRanks(5, 18);
    }

    @Test
    void byDefaultTheBetterPlayerAlsoSwaps() {
        giveRank(killer, 5);
        giveRank(victim, 18);
        chat(killer);
        kill();
        assertRanks(18, 5);
        assertTrue(chat(killer).contains("Killer killed Victim and fell from #5 to #18."));
        assertEquals(1, profile(victim).ranksStolen());
        assertEquals(1, profile(killer).ranksLost());
    }

    @Test
    void upgradeOnlyKeepsTheBetterRankOfTheKiller() {
        set("rank-swap.mode", "UPGRADE_ONLY");
        giveRank(killer, 5);
        giveRank(victim, 18);
        kill();
        assertRanks(5, 18);
        victim.respawn();
        kill(victim, killer);
        assertRanks(18, 5);
    }

    @Test
    void twoVanillaPlayersKeepTheirRanks() {
        giveRank(killer, 900);
        giveRank(victim, 41);
        kill();
        assertRanks(900, 41);
        assertEquals(1, profile(killer).kills());
        assertEquals(1, profile(victim).deaths());
        assertEquals(0, profile(killer).totalSwaps());
    }

    @Test
    void aKillerWithoutAnyRankLeavesTheVictimWithoutOne() {
        giveRank(victim, 7);
        kill();
        assertRanks(7, 0);
        assertEquals(1, services().ranks().rankedCount());
    }

    @Test
    void nothingCanBeStolenFromAPlayerWithoutARank() {
        giveRank(killer, 7);
        kill();
        assertRanks(7, 0);
    }

    @Test
    void bypassSwitchAndWorldsPreventSwaps() {
        giveRank(killer, 500);
        giveRank(victim, 12);
        killer.addAttachment(plugin, "tieredsmp.bypass", true);
        kill();
        assertRanks(500, 12);
        killer.addAttachment(plugin, "tieredsmp.bypass", false);

        set("rank-swap.enabled", false);
        killAgain();
        assertRanks(500, 12);

        set("rank-swap.enabled", true);
        set("rank-swap.disabled-worlds", List.of(victim.getWorld().getName()));
        killAgain();
        assertRanks(500, 12);

        set("rank-swap.disabled-worlds", List.of());
        killAgain();
        assertRanks(12, 500);
    }

    @Test
    void theCooldownStopsTradingKills() {
        set("rank-swap.same-players-cooldown-seconds", 300);
        giveRank(killer, 500);
        giveRank(victim, 12);
        kill();
        assertRanks(12, 500);
        victim.respawn();
        kill(victim, killer);
        assertRanks(12, 500);
    }

    @Test
    void deathsWithoutAKillerChangeNothing() {
        giveRank(victim, 12);
        victim.damage(1000);
        assertEquals(12, rank(victim));
        assertEquals(1, profile(victim).deaths());
    }

    @Test
    void killsDuringTheSlotMachineDoNotCount() {
        console("tieredsmp start");
        ticks(120);
        int killerRank = rank(killer);
        int victimRank = rank(victim);
        victim.setHealth(0);
        assertRanks(killerRank, victimRank);
        kill(killer, victim);
        assertRanks(killerRank, victimRank);
        ticks(900);
        assertFalse(services().animations().isCeremonyRunning());
    }

    @Test
    void otherPluginsCanPreventASwap() {
        giveRank(killer, 500);
        giveRank(victim, 12);
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onSwap(RankSwapEvent event) {
                assertEquals(500, event.getKillerRank());
                assertEquals(12, event.getVictimRank());
                event.setCancelled(true);
            }
        }, plugin);
        kill();
        assertRanks(500, 12);
    }

    @Test
    void swappedRanksAreStillThereAfterBothLeft() {
        giveRank(killer, 500);
        giveRank(victim, 12);
        kill();
        killer.disconnect();
        victim.disconnect();
        settle();
        assertEquals("Killer", services().ranks().holder(12).orElseThrow().name());
        assertEquals("Victim", services().ranks().holder(500).orElseThrow().name());
    }

    private void killAgain() {
        victim.respawn();
        kill();
    }

    private void kill() {
        kill(killer, victim);
    }

    private static void kill(PlayerMock attacker, PlayerMock target) {
        target.simulateDamage(1000, attacker);
        assertTrue(target.isDead());
    }

    private void assertRanks(int killerRank, int victimRank) {
        assertEquals(killerRank, rank(killer), "rank of the killer");
        assertEquals(victimRank, rank(victim), "rank of the victim");
    }

    private double hearts(int rank) {
        return services().settings().bonusTable().of(rank).hearts() * 2;
    }
}
