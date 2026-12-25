package dev.tieredsmp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tieredsmp.command.CommandCatalog;
import java.util.List;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class CommandTest extends PluginTest {

    private PlayerMock admin;
    private PlayerMock player;

    @BeforeEach
    void joinPlayers() {
        admin = join("Admin");
        admin.setOp(true);
        player = join("Steve");
    }

    @Test
    void setRankSwapsWithTheCurrentHolder() {
        assertTrue(run(admin, "tieredsmp setrank Steve 5").contains("Steve is now #5"));
        assertEquals(5, rank(player));
        assertTrue(run(admin, "tieredsmp setrank Admin #5").contains("Steve held it and is now"));
        assertEquals(5, rank(admin));
        assertEquals(0, rank(player));
        assertTrue(run(admin, "tieredsmp setrank Admin 5").contains("already has #5"));
    }

    @Test
    void wrongInputIsExplained() {
        assertTrue(run(admin, "tieredsmp setrank Steve 0").contains("whole number from 1 to 1000"));
        assertTrue(run(admin, "tieredsmp setrank Steve 1001").contains("whole number from 1 to 1000"));
        assertTrue(run(admin, "tieredsmp setrank Steve abc").contains("whole number from 1 to 1000"));
        assertTrue(run(admin, "tieredsmp setrank Steve 99999999999999").contains("whole number from 1 to 1000"));
        assertTrue(run(admin, "tieredsmp setrank Steve").contains("Usage: /tieredsmp setrank <player> <rank>"));
        assertTrue(run(admin, "tieredsmp setrank Nobody 5").contains("No player named Nobody"));
        assertTrue(run(admin, "tieredsmp reroll Nobody").contains("Nobody is not online"));
        assertTrue(run(admin, "tieredsmp swap Steve Steve").contains("two different players"));
        assertTrue(run(admin, "tieredsmp nonsense").contains("Unknown command"));
        assertEquals(0, rank(player));
    }

    @Test
    void namesWithFormattingAreShownAsText() {
        assertTrue(run(admin, "tieredsmp setrank <red>x</red> 5").contains("No player named <red>x</red>"));
    }

    @Test
    void swapAndRemove() {
        run(admin, "tieredsmp setrank Steve 5");
        run(admin, "tieredsmp setrank Admin 300");
        assertTrue(run(admin, "tieredsmp swap Steve Admin").contains("Swapped Steve (now #300) and Admin (now #5)"));
        assertEquals(300, rank(player));
        assertEquals(5, rank(admin));
        assertTrue(run(admin, "tieredsmp removerank Steve").contains("Removed the rank of Steve"));
        assertEquals(0, rank(player));
        assertTrue(run(admin, "tieredsmp removerank Steve").contains("has no rank"));
    }

    @Test
    void offlinePlayersCanBeManaged() {
        player.disconnect();
        settle();
        assertTrue(run(admin, "tieredsmp setrank steve 7").contains("Steve is now #7"));
        assertEquals("Steve", services().ranks().holder(7).orElseThrow().name());
        assertTrue(run(admin, "tieredsmp info steve").contains("Offline"));
    }

    @Test
    void playersCannotUseAdminCommands() {
        for (CommandCatalog.Entry entry : CommandCatalog.ENTRIES) {
            if (entry.access() == CommandCatalog.Access.ADMIN) {
                assertTrue(run(player, entry.command().substring(1)).contains("You don't have permission"),
                        entry.command());
            }
        }
        assertFalse(services().season().isRunning());
    }

    @Test
    void infoListPlaytimeAndHelp() {
        run(admin, "tieredsmp setrank Steve 3");
        String info = run(player, "tieredsmp info");
        assertTrue(info.contains("Rank #3 LEGENDARY"), info);
        assertTrue(info.contains("Hearts 19.5") && info.contains("Potions 190%") && info.contains("XP +87.5%")
                && info.contains("Extra slots 48"), info);
        String list = run(player, "tieredsmp list");
        assertTrue(list.contains("page 1 of 1") && list.contains("#3 Steve"), list);
        String playtime = run(player, "playtime");
        assertTrue(playtime.startsWith("Total Playtime\n Hours 0\n Minutes 0\n Seconds "), playtime);
        assertTrue(run(player, "playtime Admin").startsWith("Total Playtime of Admin"));
        assertTrue(run(player, "tieredsmp help").contains("/einv - "));
        assertFalse(run(player, "tieredsmp help").contains("/tieredsmp start"));
        assertTrue(run(admin, "tieredsmp help").contains("/tieredsmp start - "));
    }

    @Test
    void theConsoleCanUseEveryCommand() {
        for (String command : List.of("tieredsmp", "tieredsmp help", "tieredsmp list", "tieredsmp info",
                "tieredsmp info Steve", "tieredsmp debug toggle", "tieredsmp debug slots", "einv", "einv Steve",
                "playtime", "playtime Steve", "tieredsmp reload", "tieredsmp start", "tieredsmp randomize",
                "tieredsmp reset confirm")) {
            console(command);
        }
    }

    @Test
    void suggestionsFitTheArgument() {
        assertEquals(List.of("info", "list", "help").stream().sorted().toList(), complete(player, "tieredsmp "));
        assertEquals(13, complete(admin, "tieredsmp ").size());
        assertEquals(List.of("randomize", "reload", "removerank", "reroll", "reset"), complete(admin, "tieredsmp r"));
        assertEquals(List.of("Steve"), complete(admin, "tieredsmp setrank st"));
        assertEquals(List.of("1", "10", "100", "1000"), complete(admin, "tieredsmp setrank Steve 1"));
        assertEquals(List.of(), complete(admin, "tieredsmp setrank Steve 1 "));
        assertEquals(List.of("confirm"), complete(admin, "tieredsmp start "));
        assertEquals(List.of("slots", "toggle"), complete(admin, "tieredsmp debug "));
        assertEquals(List.of(), complete(player, "tieredsmp setrank "));
        assertEquals(List.of(), complete(player, "einv "));
        assertEquals(List.of("Admin", "Steve"), complete(player, "playtime "));
    }

    @Test
    void renamedPermissionsWorkAtOnce() {
        set("permissions.admin", "myserver.staff");
        assertTrue(run(player, "tieredsmp removerank Steve").contains("You don't have permission"));
        player.addAttachment(plugin, "myserver.staff", true);
        assertTrue(run(player, "tieredsmp removerank Steve").contains("has no rank"));
    }

    private String run(PlayerMock sender, String command) {
        chat(sender);
        sender.performCommand(command);
        settle();
        return chat(sender);
    }

    private List<String> complete(Player sender, String line) {
        return server.getCommandMap().tabComplete(sender, line);
    }
}
