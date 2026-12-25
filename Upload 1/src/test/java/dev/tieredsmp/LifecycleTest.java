package dev.tieredsmp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tieredsmp.integration.PlaceholderResolver;
import dev.tieredsmp.player.PlayerRecord;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Starting, stopping and reloading. */
class LifecycleTest extends PluginTest {

    @Test
    void everythingIsSavedWhenTheServerStops() throws Exception {
        PlayerMock player = join("Saved");
        giveRank(player, 17);
        profile(player).countKill();
        server.getPluginManager().disablePlugin(plugin);
        try (DatabaseReader database = new DatabaseReader(plugin.getDataPath().resolve("data.db"))) {
            PlayerRecord stored = database.player(player.getUniqueId()).orElseThrow();
            assertEquals("Saved", stored.name());
            assertEquals(17, stored.rank());
            assertEquals(17, stored.bestRank());
            assertEquals(1, stored.kills());
            assertTrue(stored.lastSeen() > 0);
        }
    }

    @Test
    void stoppingInTheMiddleOfTheSlotMachineKeepsTheRanks() throws Exception {
        List<PlayerMock> players = join(25);
        console("tieredsmp start");
        ticks(150);
        assertTrue(profile(players.getFirst()).isRankHidden());
        int[] ranks = players.stream().mapToInt(this::rank).toArray();
        server.getPluginManager().disablePlugin(plugin);
        try (DatabaseReader database = new DatabaseReader(plugin.getDataPath().resolve("data.db"))) {
            for (int i = 0; i < ranks.length; i++) {
                assertEquals(ranks[i], database.player(players.get(i).getUniqueId()).orElseThrow().rank());
            }
        }
    }

    @Test
    void automaticSavesWriteOnlyWhatChanged() throws Exception {
        PlayerMock player = join("Auto");
        settle();
        profile(player).countKill();
        ticks(60 * 20 + 1);
        settle();
        try (DatabaseReader database = new DatabaseReader(plugin.getDataPath().resolve("data.db"))) {
            assertEquals(1, database.player(player.getUniqueId()).orElseThrow().kills());
        }
    }

    @Test
    void aBrokenConfigIsReportedAndTheOldSettingsStay() throws Exception {
        PlayerMock admin = join("Admin");
        admin.setOp(true);
        Path file = plugin.getDataPath().resolve("config.yml");
        String good = Files.readString(file);
        Object before = services().settings();
        Files.writeString(file, good.replace("general:\n", "general:\n\tdebug: [true\n"));
        chat(admin);
        admin.performCommand("tieredsmp reload");
        StringBuilder answer = new StringBuilder();
        waitUntil(() -> answer.append(chat(admin)).toString().contains("config.yml has an error"));
        assertEquals(before, services().settings());
        assertTrue(Files.readString(file).contains("[true"), "the broken file must not be replaced");

        Files.writeString(file, good.replace("max-rank: 1000", "max-rank: 500"));
        admin.performCommand("tieredsmp reload");
        waitUntil(() -> answer.append(chat(admin)).toString().contains("Reloaded in"));
        assertEquals(500, services().settings().ranks().maxRank());
    }

    @Test
    void valuesThatMakeNoSenseFallBackToTheDefaults() throws Exception {
        Path file = plugin.getDataPath().resolve("config.yml");
        Files.writeString(file, Files.readString(file)
                .replace("admin: \"tieredsmp.admin\"", "admin: \"\"")
                .replace("no-permission: \"<prefix>", "no-permission: \"\u00A7c")
                .replace("material: BARRIER", "material: AIR")
                .replace("max-rank: 1000", "max-rank: many"));
        Object before = services().settings();
        console("tieredsmp reload");
        waitUntil(() -> services().settings() != before);
        PlayerMock player = join("Nobody");
        chat(player);
        player.performCommand("tieredsmp start");
        assertTrue(chat(player).contains("You don't have permission"));
        assertEquals(Material.BARRIER, services().settings().gui().menu("common").icon("close").material());
        assertEquals(1000, services().settings().ranks().maxRank());
    }

    @Test
    void aFileWithTheWrongEncodingIsExplained() throws Exception {
        PlayerMock admin = join("Admin");
        admin.setOp(true);
        Path file = plugin.getDataPath().resolve("config.yml");
        Files.write(file, "general:\n  prefix: \"\u00BB\"\n".getBytes(StandardCharsets.ISO_8859_1));
        chat(admin);
        admin.performCommand("tieredsmp reload");
        StringBuilder answer = new StringBuilder();
        waitUntil(() -> answer.append(chat(admin)).toString().contains("not saved as UTF-8"));
    }

    @Test
    void changesInTheGameKeepCommentsInTheFile() throws Exception {
        Path file = plugin.getDataPath().resolve("config.yml");
        String before = Files.readString(file);
        set("animation.speed", 1.5);
        assertEquals(before.replace("  speed: 1.0\n  # What happens when", "  speed: 1.5\n  # What happens when"),
                Files.readString(file));
        assertEquals(1.5, services().settings().animation().speed());
    }

    @Test
    void theFileIsWatchedWhenTheOptionIsOn() throws Exception {
        set("general.watch-config-file", true);
        Path file = plugin.getDataPath().resolve("config.yml");
        Files.writeString(file, Files.readString(file).replace("max-rank: 1000", "max-rank: 800"));
        Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis() + 5_000));
        waitUntil(() -> services().settings().ranks().maxRank() == 800);
    }

    @Test
    void placeholdersHaveValues() {
        PlayerMock player = join("Holder");
        giveRank(player, 3);
        PlaceholderResolver resolver = new PlaceholderResolver(services().config(), services().profiles(),
                services().ranks(), services().formatter(), services().bonuses(), services().playtime(),
                services().season());
        assertEquals("3", resolver.resolve(player.getUniqueId(), "rank"));
        assertEquals("legendary", resolver.resolve(player.getUniqueId(), "tier"));
        assertEquals("yes", resolver.resolve(player.getUniqueId(), "special"));
        assertEquals("19.51", resolver.resolve(player.getUniqueId(), "hearts"));
        assertEquals("Holder", resolver.resolve(null, "top_3"));
        assertEquals("0", resolver.resolve(null, "season"));
        for (String name : List.of("rank_colored", "rank_minimessage", "tier_colored", "tier_minimessage", "potion",
                "xp", "slots", "kills", "deaths", "swaps", "stolen", "lost", "best_rank", "playtime", "playtime_hours",
                "season_running", "ranked_players", "top_3_playtime", "top_3_kills", "top_3_tier", "top_999")) {
            String value = resolver.resolve(player.getUniqueId(), name);
            assertFalse(value == null || value.isEmpty(), name);
        }
        assertNull(resolver.resolve(player.getUniqueId(), "does_not_exist"));
        assertEquals("", resolver.resolve(null, "rank"));
    }
}
