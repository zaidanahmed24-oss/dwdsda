package dev.tieredsmp.animation.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tieredsmp.PluginTest;
import dev.tieredsmp.config.settings.AnimationSettings.DigitLook;
import dev.tieredsmp.rank.RankTier;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.simulate.entity.PlayerSimulation;

/** Plays the complete slot machine for a simulated player. */
class SlotMachineSessionTest extends PluginTest {

    private PlayerMock player;

    @BeforeEach
    void joinPlayer() {
        player = join("Gambler");
    }

    @Test
    void theWinningLineShowsTheRank() {
        for (int rank : new int[] {1, 7, 40, 41, 385, 1000}) {
            services().animations().preview(player, rank, 1);
            waitForTitle("NO BONUS", "WIN", "JACKPOT");
            ticks(1);
            RankTier tier = services().formatter().tier(rank);
            DigitLook look = new DigitLook(tier.win().digit(), tier.win().background());
            String digits = String.format("%04d", rank);
            MachineLayout layout = new MachineLayout(4);
            for (int reel = 0; reel < 4; reel++) {
                ItemStack expected = DigitBanner.create(digits.charAt(reel) - '0', look.digit(), look.background());
                assertEquals(expected, screen().getItem(layout.reelSlot(reel, 1)), "rank " + rank + " reel " + reel);
            }
            ticks(400);
            assertFalse(services().animations().machineOf(player).isPresent());
            assertEquals(InventoryType.CRAFTING, player.getOpenInventory().getType());
        }
        assertEquals(0, rank(player), "a preview must not change the rank");
    }

    @Test
    void theTitleRevealsOneReelAfterTheOther() {
        services().animations().preview(player, 12, 1);
        waitForTitle("Pull the lever");
        List<String> titles = new ArrayList<>();
        for (int i = 0; i < 600 && services().animations().machineOf(player).isPresent(); i++) {
            String title = title();
            if (titles.isEmpty() || !titles.getLast().equals(title)) {
                titles.add(title);
            }
            ticks(1);
        }
        assertEquals("♠ ♥ Pull the lever! ♦ ♣", titles.get(0));
        assertEquals(List.of("Rolling 0 ? ? ?", "Rolling 0 0 ? ?", "Rolling 0 0 1 ?"), titles.subList(1, 4));
        assertTrue(titles.get(4).contains("RARE WIN"), titles.toString());
    }

    @Test
    void theLeverStartsTheReels() {
        for (int slot : new int[] {MachineLayout.BUTTON, 17, 26, 35}) {
            services().animations().preview(player, 5, 1);
            waitForTitle("Pull the lever");
            ticks(30);
            Material button = screen().getItem(MachineLayout.BUTTON).getType();
            assertTrue(button == Material.LIME_CONCRETE || button == Material.GREEN_CONCRETE, button.toString());
            assertTrue(click(0), "nothing can be taken out");
            ticks(2);
            assertTrue(screen().getItem(MachineLayout.BUTTON).getType().name().endsWith("CONCRETE"));
            assertTrue(click(slot));
            ticks(2);
            assertEquals(Material.RED_CONCRETE, screen().getItem(MachineLayout.BUTTON).getType());
        }
    }

    @Test
    void closingTheMachineContinuesInTheTitle() {
        console("tieredsmp start");
        waitForTitle("Pull the lever");
        player.closeInventory(InventoryCloseEvent.Reason.PLAYER);
        ticks(20);
        assertEquals(InventoryType.CRAFTING, player.getOpenInventory().getType());
        assertTrue(profile(player).isRankHidden());
        ticks(500);
        assertFalse(profile(player).isRankHidden());
        assertFalse(services().animations().isCeremonyRunning());
    }

    @Test
    void theMachineCanComeBackWhenItIsClosed() {
        set("animation.on-close", "REOPEN");
        services().animations().preview(player, 5, 1);
        waitForTitle("Pull the lever");
        for (int i = 0; i < 10; i++) {
            player.closeInventory(InventoryCloseEvent.Reason.PLAYER);
            ticks(3);
            assertInstanceOf(MachineScreen.class, screen().getHolder());
        }
    }

    @Test
    void playersAreProtectedUntilTheShowIsOver() {
        services().animations().preview(player, 5, 1);
        ticks(5);
        assertTrue(damage().isCancelled());
        ticks(900);
        assertFalse(damage().isCancelled());
        set("animation.protect-players", false);
        services().animations().preview(player, 5, 1);
        ticks(5);
        assertFalse(damage().isCancelled());
    }

    @Test
    void protectedPlayersCannotHurtOthers() {
        PlayerMock other = join("Other");
        services().animations().preview(player, 5, 1);
        ticks(5);
        DamageSource attack = DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(player)
                .withDirectEntity(player).build();
        other.simulateDamage(4, attack);
        assertEquals(20.0, other.getHealth());
        ticks(900);
        other.simulateDamage(4, attack);
        assertEquals(16.0, other.getHealth());
    }

    @Test
    void theHudModeNeverOpensAMenu() {
        set("animation.screen", "HUD");
        console("tieredsmp start");
        for (int i = 0; i < 700; i++) {
            ticks(1);
            assertEquals(InventoryType.CRAFTING, player.getOpenInventory().getType());
        }
        assertFalse(services().animations().isCeremonyRunning());
        assertTrue(profile(player).visibleRank() > 0);
    }

    @Test
    void deadPlayersGetTheirRankToo() {
        player.damage(1000);
        assertTrue(player.isDead());
        console("tieredsmp start");
        ticks(900);
        assertFalse(services().animations().isCeremonyRunning());
        assertTrue(profile(player).visibleRank() > 0);
    }

    @Test
    void withoutAnimationTheRanksAreThereAtOnce() {
        set("animation.enabled", false);
        console("tieredsmp start");
        assertTrue(profile(player).visibleRank() > 0);
        assertFalse(services().animations().isCeremonyRunning());
    }

    @Test
    void theSpeedChangesTheLength() {
        assertEquals(2.0, (double) showLength(0.5) / showLength(1.0), 0.15);
        assertEquals(0.5, (double) showLength(2.0) / showLength(1.0), 0.15);
    }

    @Test
    void otherReelCountsWork() {
        for (int maxRank : new int[] {41, 99, 100, 9999, 10_000}) {
            set("ranks.max-rank", maxRank);
            services().animations().preview(player, Math.min(maxRank, 40), 1);
            waitForTitle("Pull the lever");
            ticks(800);
            assertFalse(services().animations().machineOf(player).isPresent());
        }
    }

    private int showLength(double speed) {
        set("animation.speed", speed);
        set("animation.lever.enabled", false);
        services().animations().preview(player, 5, 1);
        int ticks = 0;
        while (services().animations().machineOf(player).isPresent()) {
            ticks(1);
            ticks++;
        }
        return ticks;
    }

    private void waitForTitle(String... parts) {
        waitUntil(() -> {
            String title = title();
            for (String part : parts) {
                if (title.contains(part)) {
                    return true;
                }
            }
            return false;
        });
    }

    private String title() {
        return PlainTextComponentSerializer.plainText().serialize(player.getOpenInventory().title());
    }

    private Inventory screen() {
        return player.getOpenInventory().getTopInventory();
    }

    private boolean click(int slot) {
        return new PlayerSimulation(player).simulateInventoryClick(player.getOpenInventory(), ClickType.LEFT, slot)
                .isCancelled();
    }

    private EntityDamageEvent damage() {
        EntityDamageEvent event = new EntityDamageEvent(player, EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(), 1.0);
        event.callEvent();
        return event;
    }
}
