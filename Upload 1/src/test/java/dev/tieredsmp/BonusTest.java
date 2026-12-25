package dev.tieredsmp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import java.util.List;
import java.util.Map;
import org.bukkit.event.entity.EntityPotionEffectEvent.Cause;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerRespawnEvent.RespawnReason;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class BonusTest extends PluginTest {

    private PlayerMock player;

    @BeforeEach
    void joinPlayer() {
        player = join("Bonus");
    }

    @Test
    void heartsFollowTheTable() {
        Map.of(40, 10.5, 39, 10.75, 38, 11.0, 2, 19.75, 1, 20.0, 41, 10.0, 1000, 10.0).forEach((rank, hearts) -> {
            giveRank(player, rank);
            assertEquals(hearts * 2, maxHealth(player), 1e-6, "rank " + rank);
        });
    }

    @Test
    void newHeartsAreFilledAndLostHeartsAreCutOff() {
        giveRank(player, 1);
        assertEquals(40.0, player.getHealth(), 1e-6);
        player.setHealth(35);
        giveRank(player, 1000);
        assertEquals(20.0, maxHealth(player), 1e-6);
        assertEquals(20.0, player.getHealth(), 1e-6);
        player.setHealth(5);
        giveRank(player, 1);
        assertEquals(25.0, player.getHealth(), 1e-6);
    }

    @Test
    void theHealthModifierIsNeverAddedTwice() {
        giveRank(player, 1);
        services().bonuses().apply(player);
        services().bonuses().refreshAll();
        player.disconnect();
        settle();
        player.reconnect();
        waitUntil(() -> services().profiles().of(player).isPresent());
        assertEquals(40.0, maxHealth(player), 1e-6);
    }

    @Test
    void respawningPlayersHaveAllTheirHearts() {
        giveRank(player, 1);
        player.damage(1000);
        assertTrue(player.isDead());
        player.respawn();
        player.setHealth(20);
        new PlayerPostRespawnEvent(player, player.getLocation(), false, false, false, RespawnReason.DEATH).callEvent();
        assertEquals(40.0, maxHealth(player), 1e-6);
    }

    @Test
    void experienceIsMultipliedWithoutLosingFractions() {
        giveRank(player, 1);
        assertEquals(20, collect(10));
        giveRank(player, 40);
        // 5 percent of 1 is less than one point, but it adds up: 40 orbs give 2 extra points.
        int total = 0;
        for (int i = 0; i < 40; i++) {
            total += collect(1);
        }
        assertEquals(42, total, 1);
        giveRank(player, 41);
        assertEquals(10, collect(10));
        assertEquals(-10, collect(-10));
    }

    @Test
    void potionsLastLonger() {
        Map.of(40, 1050, 30, 1150, 20, 1300, 10, 1600, 5, 1800, 1, 2000, 41, 1000).forEach((rank, expected) -> {
            giveRank(player, rank);
            for (PotionEffectType type : List.of(PotionEffectType.STRENGTH, PotionEffectType.SPEED,
                    PotionEffectType.FIRE_RESISTANCE, PotionEffectType.POISON)) {
                player.addPotionEffect(new PotionEffect(type, 1000, 1, true, false, true), Cause.POTION_DRINK);
                PotionEffect effect = player.getPotionEffect(type);
                assertEquals(expected, effect.getDuration(), "rank " + rank + " " + type.getKey());
                assertEquals(1, effect.getAmplifier());
                assertTrue(effect.isAmbient());
                assertFalse(effect.hasParticles());
                assertTrue(effect.hasIcon());
                player.removePotionEffect(type);
            }
        });
    }

    @Test
    void infiniteAndIgnoredEffectsKeepTheirLength() {
        giveRank(player, 1);
        PotionEffect infinite = new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0);
        player.addPotionEffect(infinite);
        assertTrue(player.getPotionEffect(PotionEffectType.SPEED).isInfinite());

        set("bonuses.potion-duration.ignored-causes", List.of("BEACON"));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 100, 0), Cause.BEACON);
        assertEquals(100, player.getPotionEffect(PotionEffectType.HASTE).getDuration());
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 0), Cause.FOOD);
        assertEquals(200, player.getPotionEffect(PotionEffectType.REGENERATION).getDuration());
    }

    @Test
    void theEffectCommandSucceedsAndLastsLongerToo() {
        giveRank(player, 1);
        assertFalse(player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 1000, 1), Cause.COMMAND)
                .isCancelled(), "/effect would report a failure");
        ticks(1);
        assertEquals(2000, player.getPotionEffect(PotionEffectType.SPEED).getDuration(), 1);
    }

    @Test
    void switchedOffBonusesDoNothing() {
        giveRank(player, 1);
        set("bonuses.hearts.enabled", false);
        set("bonuses.potion-duration.enabled", false);
        set("bonuses.experience.enabled", false);
        assertEquals(20.0, maxHealth(player), 1e-6);
        assertEquals(10, collect(10));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 0));
        assertEquals(100, player.getPotionEffect(PotionEffectType.SPEED).getDuration());
        set("bonuses.hearts.enabled", true);
        assertEquals(40.0, maxHealth(player), 1e-6);
    }

    @Test
    void changedValuesApplyAtOnce() {
        giveRank(player, 5);
        set("bonuses.hearts.values.5", 15.5);
        assertEquals(31.0, maxHealth(player), 1e-6);
    }

    @Test
    void lentBonusesEndWhenThePlayerLeaves() {
        giveRank(player, 500);
        console("tieredsmp givebonus Bonus 1");
        assertEquals(40.0, maxHealth(player), 1e-6);
        assertEquals(500, rank(player));
        console("tieredsmp givebonus Bonus clear");
        assertEquals(20.0, maxHealth(player), 1e-6);
        console("tieredsmp givebonus Bonus 1");
        player.disconnect();
        settle();
        player.reconnect();
        waitUntil(() -> services().profiles().of(player).isPresent());
        assertEquals(20.0, maxHealth(player), 1e-6);
    }

    @Test
    void playersWithoutARankAreVanilla() {
        assertEquals(20.0, maxHealth(player), 1e-6);
        assertEquals(10, collect(10));
        assertNull(player.getPotionEffect(PotionEffectType.SPEED));
    }

    private int collect(int amount) {
        PlayerExpChangeEvent event = new PlayerExpChangeEvent(player, amount);
        event.callEvent();
        return event.getAmount();
    }
}
