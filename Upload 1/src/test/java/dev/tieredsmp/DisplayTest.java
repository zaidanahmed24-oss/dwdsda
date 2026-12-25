package dev.tieredsmp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Tab list and name tags. */
class DisplayTest extends PluginTest {

    @Test
    void ranksAreShownInTheTabListAndAboveTheHead() {
        PlayerMock player = join("Shown");
        giveRank(player, 2);
        assertEquals("#2 | Shown", tabName(player));
        assertEquals("tieredsmp_2", scoreboard().getEntryTeam("Shown").getName());
        giveRank(player, 500);
        assertEquals("#500 | Shown", tabName(player));
        assertNull(scoreboard().getEntryTeam("Shown"));
    }

    @Test
    void theBestRankIsAtTheTopOfTheTabList() {
        PlayerMock first = join("First");
        PlayerMock second = join("Second");
        PlayerMock unranked = join("Unranked");
        giveRank(first, 1);
        giveRank(second, 2);
        assertTrue(first.getPlayerListOrder() > second.getPlayerListOrder());
        assertTrue(second.getPlayerListOrder() > unranked.getPlayerListOrder());
    }

    @Test
    void manyChangesAtOnceAreSpreadOverSeveralTicks() {
        List<PlayerMock> players = join(35);
        ticks(5);
        console("tieredsmp randomize");
        ticks(5);
        for (PlayerMock player : players) {
            assertEquals("#" + rank(player) + " | " + player.getName(), tabName(player));
            assertEquals("tieredsmp_" + rank(player), scoreboard().getEntryTeam(player.getName()).getName());
        }
    }

    @Test
    void otherTeamsAreLeftAlone() {
        PlayerMock player = join("Member");
        scoreboard().registerNewTeam("clan").addEntry("Member");
        giveRank(player, 2);
        assertEquals("clan", scoreboard().getEntryTeam("Member").getName());
    }

    @Test
    void everythingIsRemovedWhenThePluginStops() {
        PlayerMock player = join("Shown");
        giveRank(player, 2);
        server.getPluginManager().disablePlugin(plugin);
        assertEquals("Shown", tabName(player));
        assertTrue(scoreboard().getTeams().stream().noneMatch(team -> team.getName().startsWith("tieredsmp_")));
    }

    private Scoreboard scoreboard() {
        return server.getScoreboardManager().getMainScoreboard();
    }

    private static String tabName(Player player) {
        return PlainTextComponentSerializer.plainText().serialize(player.playerListName());
    }
}
