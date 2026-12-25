package dev.tieredsmp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.gui.menu.BonusEditMenu;
import dev.tieredsmp.gui.menu.BonusTableMenu;
import dev.tieredsmp.gui.menu.ConfirmMenu;
import dev.tieredsmp.gui.menu.HelpMenu;
import dev.tieredsmp.gui.menu.HubMenu;
import dev.tieredsmp.gui.menu.MainMenu;
import dev.tieredsmp.gui.menu.ManageMenu;
import dev.tieredsmp.gui.menu.PlayerListMenu;
import dev.tieredsmp.gui.menu.PreferencesMenu;
import dev.tieredsmp.gui.menu.RankingsMenu;
import dev.tieredsmp.gui.menu.SettingsMenu;
import dev.tieredsmp.player.PlayerPreference;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.simulate.entity.PlayerSimulation;

class MenuTest extends PluginTest {

    private static final List<ClickType> CLICKS = List.of(ClickType.LEFT, ClickType.RIGHT, ClickType.SHIFT_LEFT,
            ClickType.SHIFT_RIGHT, ClickType.DOUBLE_CLICK, ClickType.NUMBER_KEY, ClickType.DROP, ClickType.MIDDLE);

    private PlayerMock admin;
    private PlayerMock player;

    @BeforeEach
    void joinPlayers() {
        set("extra-inventory.save-player-data", false);
        admin = join("Admin");
        admin.setOp(true);
        player = join("Steve");
    }

    @Test
    void adminsAndPlayersGetTheirOwnMenu() {
        admin.performCommand("tieredsmp");
        assertInstanceOf(MainMenu.class, menu(admin));
        player.performCommand("tieredsmp");
        assertInstanceOf(HubMenu.class, menu(player));
    }

    @Test
    void everyButtonOfTheMainMenuOpensItsMenu() {
        openFromMain("players", PlayerListMenu.class);
        openFromMain("rankings", RankingsMenu.class);
        openFromMain("settings", SettingsMenu.class);
        openFromMain("config", BonusTableMenu.class);
        openFromMain("help", HelpMenu.class);
        openFromMain("randomize", ConfirmMenu.class);
        openFromMain("reroll", ConfirmMenu.class);
        admin.performCommand("tieredsmp");
        click(admin, slot("main", "start"), ClickType.LEFT);
        assertTrue(services().animations().isCeremonyRunning());
        ticks(900);
    }

    @Test
    void promoteAndDemoteFromTheManageMenu() {
        giveRank(player, 20);
        giveRank(admin, 19);
        openManageMenu();
        click(admin, slot("manage", "promote"), ClickType.LEFT);
        assertEquals(19, rank(player));
        assertEquals(20, rank(admin));
        click(admin, slot("manage", "promote"), ClickType.SHIFT_LEFT);
        assertEquals(14, rank(player));
        click(admin, slot("manage", "demote"), ClickType.LEFT);
        assertEquals(15, rank(player));
        click(admin, slot("manage", "random-rank"), ClickType.LEFT);
        assertNotEquals(0, rank(player));
        click(admin, slot("manage", "remove-rank"), ClickType.LEFT);
        assertInstanceOf(ConfirmMenu.class, menu(admin));
        click(admin, slot("confirm", "yes"), ClickType.LEFT);
        assertEquals(0, rank(player));
        assertInstanceOf(ManageMenu.class, menu(admin));
    }

    @Test
    void bonusesAreEditedInTheGame() {
        giveRank(player, 40);
        admin.performCommand("tieredsmp");
        click(admin, slot("main", "config"), ClickType.LEFT);
        click(admin, 39, ClickType.LEFT);
        assertInstanceOf(BonusEditMenu.class, menu(admin));
        double before = maxHealth(player);
        clickAndWaitForConfig(slot("config-rank", "hearts"));
        assertEquals(before + 0.5, maxHealth(player), 1e-6, "one click adds a quarter of a heart");
        assertTrue(services().config().current().bonuses().hearts().values().isListed(40));
    }

    @Test
    void settingsAreSwitchedInTheGame() {
        admin.performCommand("tieredsmp");
        click(admin, slot("main", "settings"), ClickType.LEFT);
        boolean before = services().settings().bonuses().hearts().enabled();
        clickAndWaitForConfig(slot("settings", "hearts"));
        assertNotEquals(before, services().settings().bonuses().hearts().enabled());
        clickAndWaitForConfig(slot("settings", "hearts"));
        assertEquals(before, services().settings().bonuses().hearts().enabled());
    }

    @Test
    void playersChooseWhatTheySee() {
        player.performCommand("tieredsmp");
        click(player, slot("hub", "preferences"), ClickType.LEFT);
        assertInstanceOf(PreferencesMenu.class, menu(player));
        click(player, slot("preferences", "sounds"), ClickType.LEFT);
        assertEquals(false, profile(player).wants(PlayerPreference.SOUNDS));
        click(player, slot("preferences", "back"), ClickType.LEFT);
        assertInstanceOf(HubMenu.class, menu(player));
    }

    @Test
    void theRankingListsEveryoneOnSeveralPages() {
        for (int i = 1; i <= 60; i++) {
            giveRank(join("P" + i), i);
        }
        player.performCommand("tieredsmp");
        click(player, slot("hub", "rankings"), ClickType.LEFT);
        assertEquals(45, heads(player));
        click(player, slot("common", "next"), ClickType.LEFT);
        assertEquals(15, heads(player));
        click(player, slot("rankings", "filter-all"), ClickType.LEFT);
        assertEquals(40, heads(player));
    }

    /** Clicks around like a player who presses everything. Any exception and any logged error fails the test. */
    @Test
    void randomClicksNeverBreakAnything() {
        RandomGenerator random = RandomGeneratorFactory.of("L64X128MixRandom").create(42);
        giveRank(player, 7);
        // The simulated server has no statistics for the debug menu and cannot teleport.
        int debug = slot("main", "debug");
        int teleport = slot("manage", "teleport");
        for (int i = 0; i < 4000; i++) {
            PlayerMock who = random.nextInt(4) == 0 ? player : admin;
            if (who.getOpenInventory().getType() == InventoryType.CRAFTING) {
                who.performCommand(random.nextInt(5) == 0 ? "einv" : "tieredsmp");
                ticks(1);
                continue;
            }
            Inventory top = who.getOpenInventory().getTopInventory();
            int slot = random.nextInt(-1, top.getSize());
            if (menu(who) instanceof MainMenu && slot == debug || menu(who) instanceof ManageMenu && slot == teleport) {
                continue;
            }
            click(who, slot, CLICKS.get(random.nextInt(CLICKS.size())));
            if (random.nextInt(50) == 0) {
                who.closeInventory();
            }
        }
        settle();
    }

    private void openFromMain(String item, Class<? extends Menu> expected) {
        admin.performCommand("tieredsmp");
        click(admin, slot("main", item), ClickType.LEFT);
        assertInstanceOf(expected, menu(admin));
    }

    private void openManageMenu() {
        openFromMain("players", PlayerListMenu.class);
        Inventory list = admin.getOpenInventory().getTopInventory();
        for (int slot = 0; slot < 2 && !(menu(admin) instanceof ManageMenu); slot++) {
            assertNotNull(list.getItem(slot));
            click(admin, slot, ClickType.LEFT);
            if (!plain(admin).contains("Steve")) {
                click(admin, slot("common", "back"), ClickType.LEFT);
            }
        }
        assertInstanceOf(ManageMenu.class, menu(admin));
    }

    private static String plain(PlayerMock who) {
        return PlainTextComponentSerializer.plainText().serialize(who.getOpenInventory().title());
    }

    private int slot(String menu, String item) {
        return services().settings().gui().menu(menu).icon(item).slot();
    }

    private static Object menu(PlayerMock who) {
        return who.getOpenInventory().getTopInventory().getHolder();
    }

    private void click(PlayerMock who, int slot, ClickType type) {
        boolean cancelled = new PlayerSimulation(who).simulateInventoryClick(who.getOpenInventory(), type, slot)
                .isCancelled();
        if (menu(who) instanceof Menu) {
            assertTrue(cancelled, "items can be taken out of " + menu(who));
        }
        ticks(2);
    }

    private void clickAndWaitForConfig(int slot) {
        Object before = services().settings();
        click(admin, slot, ClickType.LEFT);
        waitUntil(() -> services().settings() != before);
    }

    private static int heads(PlayerMock who) {
        int count = 0;
        for (int slot = 0; slot < 45; slot++) {
            var item = who.getOpenInventory().getTopInventory().getItem(slot);
            count += item != null && item.getType() == Material.PLAYER_HEAD ? 1 : 0;
        }
        return count;
    }
}
