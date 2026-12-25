package dev.tieredsmp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tieredsmp.bonus.RankBonus;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.simulate.entity.PlayerSimulation;

class ExtraInventoryTest extends PluginTest {

    private PlayerMock player;

    @BeforeEach
    void joinPlayer() {
        // The simulated server cannot write player files.
        set("extra-inventory.save-player-data", false);
        player = join("Owner");
    }

    @Test
    void slotsFollowTheTable() {
        Map.of(20, 8, 19, 10, 18, 12, 10, 30, 5, 42, 1, 54, 21, 0, 40, 0, 500, 0).forEach((rank, slots) ->
                assertEquals(slots, services().settings().bonusTable().of(rank).inventorySlots(), "rank " + rank));
    }

    @Test
    void playersWithoutSlotsAreTurnedAway() {
        giveRank(player, 21);
        chat(player);
        assertFalse(open());
        assertTrue(chat(player).contains("You need rank #20 or better"));
    }

    @Test
    void onlyUnlockedSlotsCanBeUsed() {
        giveRank(player, 20);
        assertTrue(open());
        for (int slot = 0; slot < RankBonus.MAX_INVENTORY_SLOTS; slot++) {
            assertEquals(slot >= 8, click(slot, ClickType.LEFT), "slot " + slot);
        }
        // Moving items around in the player's own inventory is always fine.
        assertFalse(click(RankBonus.MAX_INVENTORY_SLOTS + 3, ClickType.LEFT));
    }

    @Test
    void itemsStayAfterClosingAndRejoining() {
        giveRank(player, 20);
        open();
        put(0, new ItemStack(Material.DIAMOND, 32));
        put(7, new ItemStack(Material.ELYTRA));
        close();
        assertEquals(0, services().inventories().loadedCount(), "nothing should stay in memory");
        player.disconnect();
        settle();
        player.reconnect();
        waitUntil(() -> services().profiles().of(player).isPresent());
        open();
        assertEquals(new ItemStack(Material.DIAMOND, 32), menu().getItem(0));
        assertEquals(new ItemStack(Material.ELYTRA), menu().getItem(7));
    }

    @Test
    void lockedItemsAreKeptAndComeBack() {
        giveRank(player, 1);
        open();
        put(0, new ItemStack(Material.DIAMOND, 5));
        put(40, new ItemStack(Material.NETHERITE_INGOT, 3));
        put(53, new ItemStack(Material.BEACON));

        // The menu closes by itself because the rank changed.
        giveRank(player, 20);
        settle();
        assertEquals(InventoryType.CRAFTING, player.getOpenInventory().getType());

        open();
        assertEquals(Material.DIAMOND, menu().getItem(0).getType());
        assertNotSame(Material.NETHERITE_INGOT, menu().getItem(40).getType());
        assertTrue(click(40, ClickType.LEFT));
        assertTrue(click(40, ClickType.SHIFT_LEFT));
        assertTrue(click(40, ClickType.NUMBER_KEY));
        put(1, new ItemStack(Material.EMERALD));
        close();

        giveRank(player, 500);
        chat(player);
        assertFalse(open());
        assertTrue(chat(player).contains("Your 4 stored items are safe."));

        giveRank(player, 1);
        open();
        assertEquals(new ItemStack(Material.DIAMOND, 5), menu().getItem(0));
        assertEquals(new ItemStack(Material.EMERALD), menu().getItem(1));
        assertEquals(new ItemStack(Material.NETHERITE_INGOT, 3), menu().getItem(40));
        assertEquals(new ItemStack(Material.BEACON), menu().getItem(53));
    }

    @Test
    void takenItemsDoNotComeBack() {
        giveRank(player, 1);
        open();
        put(3, new ItemStack(Material.DIAMOND, 5));
        close();
        open();
        put(3, null);
        close();
        open();
        assertEquals(0, countItems(menu()));
    }

    @Test
    void changesAreSavedWhileTheMenuIsStillOpen() {
        giveRank(player, 1);
        open();
        put(3, new ItemStack(Material.DIAMOND, 5));
        ticks(45);
        settle();
        // Leaving without closing first happens when the connection is lost.
        player.disconnect();
        settle();
        player.reconnect();
        waitUntil(() -> services().profiles().of(player).isPresent());
        open();
        assertEquals(new ItemStack(Material.DIAMOND, 5), menu().getItem(3));
    }

    @Test
    void ownerAndAdminShareOneMenu() {
        PlayerMock admin = join("Admin");
        admin.setOp(true);
        giveRank(player, 1);
        open();
        admin.performCommand("einv Owner");
        settle();
        assertSame(menu(), admin.getOpenInventory().getTopInventory());
        put(5, new ItemStack(Material.GOLD_BLOCK, 7));
        assertEquals(Material.GOLD_BLOCK, admin.getOpenInventory().getTopInventory().getItem(5).getType());
        close();
        admin.closeInventory();
        settle();
        assertEquals(0, services().inventories().loadedCount());
    }

    @Test
    void adminsCanOpenInventoriesOfOfflinePlayers() {
        giveRank(player, 1);
        open();
        put(5, new ItemStack(Material.GOLD_BLOCK, 7));
        close();
        player.disconnect();
        settle();
        PlayerMock admin = join("Admin");
        admin.setOp(true);
        admin.performCommand("einv owner");
        settle();
        assertEquals(new ItemStack(Material.GOLD_BLOCK, 7), admin.getOpenInventory().getTopInventory().getItem(5));
    }

    @Test
    void itemsAreStoredWhenTheServerStopsWithAnOpenMenu() throws Exception {
        giveRank(player, 1);
        open();
        put(9, new ItemStack(Material.DIAMOND_SWORD));
        put(10, new ItemStack(Material.COOKED_BEEF, 64));
        server.getPluginManager().disablePlugin(plugin);

        try (DatabaseReader database = new DatabaseReader(plugin.getDataPath().resolve("data.db"))) {
            ItemStack[] stored = database.extraInventory(player.getUniqueId());
            assertEquals(new ItemStack(Material.DIAMOND_SWORD), stored[9]);
            assertEquals(new ItemStack(Material.COOKED_BEEF, 64), stored[10]);
        }
    }

    @Test
    void switchedOffExtraInventoriesStayClosed() {
        giveRank(player, 1);
        set("bonuses.extra-inventory.enabled", false);
        chat(player);
        assertFalse(open());
        assertTrue(chat(player).contains("switched off"));
    }

    @Test
    void smallMenusShowOnlyTheRowsThatAreNeeded() {
        set("extra-inventory.show-locked-slots", false);
        giveRank(player, 18);
        open();
        assertEquals(18, menu().getSize());
        assertFalse(click(11, ClickType.LEFT));
        assertTrue(click(12, ClickType.LEFT));
    }

    /**
     * An owner and an admin move items around at random while the rank changes, menus close, the owner leaves and the
     * data is saved. In the end every item must exist exactly once.
     */
    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8})
    void itemsAreNeverLostOrDuplicated(long seed) {
        RandomGenerator random = RandomGeneratorFactory.of("L64X128MixRandom").create(seed);
        PlayerMock admin = join("Admin");
        admin.setOp(true);
        Material[] items = {Material.DIAMOND, Material.EMERALD, Material.GOLD_INGOT, Material.IRON_INGOT,
            Material.COAL, Material.APPLE, Material.BONE, Material.STICK, Material.BRICK, Material.FLINT};
        for (int i = 0; i < items.length; i++) {
            player.getInventory().setItem(i, new ItemStack(items[i], i + 1));
        }
        giveRank(player, 1);

        for (int step = 0; step < 1500; step++) {
            PlayerMock who = random.nextBoolean() ? player : admin;
            switch (random.nextInt(20)) {
                case 0 -> giveRank(player, new int[] {1, 5, 10, 18, 20, 30, 500}[random.nextInt(7)]);
                case 1 -> who.closeInventory();
                case 2 -> services().inventories().saveChanged();
                case 3 -> {
                    // Real servers close the menu of a leaving player, the simulated one does not.
                    player.closeInventory(InventoryCloseEvent.Reason.DISCONNECT);
                    player.disconnect();
                    ticks(random.nextInt(3));
                    player.reconnect();
                    waitUntil(() -> services().profiles().of(player).isPresent());
                }
                case 4, 5, 6 -> who.performCommand(who == admin ? "einv Owner" : "einv");
                case 7 -> settle();
                case 8 -> ticks(random.nextInt(50));
                default -> moveRandomItem(who, random);
            }
        }
        // A menu that was requested in the last step may still be opening.
        settle();
        player.closeInventory();
        admin.closeInventory();
        settle();
        assertEquals(0, services().inventories().loadedCount());

        // Rank 1 unlocks every slot, so the menu shows everything that is stored.
        giveRank(player, 1);
        assertTrue(open());
        Map<Material, Integer> found = new EnumMap<>(Material.class);
        for (Inventory inventory : List.of(menu(), player.getInventory(), admin.getInventory())) {
            for (ItemStack item : inventory.getContents()) {
                if (item != null) {
                    found.merge(item.getType(), item.getAmount(), Integer::sum);
                }
            }
        }
        Map<Material, Integer> expected = new EnumMap<>(Material.class);
        for (int i = 0; i < items.length; i++) {
            expected.put(items[i], i + 1);
        }
        assertEquals(expected, found);
    }

    /** Swaps a slot of the open extra inventory with a slot of the player's own inventory, if the plugin allows it. */
    private void moveRandomItem(PlayerMock who, RandomGenerator random) {
        if (who.getOpenInventory().getType() != InventoryType.CHEST) {
            return;
        }
        Inventory top = who.getOpenInventory().getTopInventory();
        int slot = random.nextInt(top.getSize());
        if (!new PlayerSimulation(who).simulateInventoryClick(who.getOpenInventory(), ClickType.LEFT, slot)
                .isCancelled()) {
            int own = random.nextInt(36);
            ItemStack taken = top.getItem(slot);
            top.setItem(slot, who.getInventory().getItem(own));
            who.getInventory().setItem(own, taken);
        }
    }

    /** Runs /einv and returns whether a menu opened. */
    private boolean open() {
        player.performCommand("einv");
        settle();
        return player.getOpenInventory().getType() != InventoryType.CRAFTING;
    }

    private void close() {
        player.closeInventory();
        settle();
    }

    private Inventory menu() {
        return player.getOpenInventory().getTopInventory();
    }

    private void put(int slot, ItemStack item) {
        assertFalse(click(slot, ClickType.LEFT));
        menu().setItem(slot, item);
    }

    /** Clicks a slot and returns whether the plugin prevented it. */
    private boolean click(int slot, ClickType type) {
        assertNotNull(player.getOpenInventory());
        return new PlayerSimulation(player).simulateInventoryClick(player.getOpenInventory(), type, slot).isCancelled();
    }

    private static int countItems(Inventory inventory) {
        int count = 0;
        for (ItemStack item : inventory.getContents()) {
            count += item == null ? 0 : 1;
        }
        return count;
    }
}
