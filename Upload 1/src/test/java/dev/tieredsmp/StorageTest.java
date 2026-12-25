package dev.tieredsmp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tieredsmp.player.PlayerRecord;
import dev.tieredsmp.player.PlayerRepository;
import dev.tieredsmp.player.SqlPlayerRepository;
import dev.tieredsmp.storage.DatabaseManager;
import dev.tieredsmp.storage.SettingsRepository;
import dev.tieredsmp.storage.SqliteDialect;
import dev.tieredsmp.util.PluginLog;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

/** Tests the database without a server. */
class StorageTest {

    @TempDir
    Path folder;

    private DatabaseManager database;
    private PlayerRepository players;

    @BeforeEach
    void open() throws Exception {
        database = new DatabaseManager(new SqliteDialect(folder.resolve("sub/data.db")), "tieredsmp_",
                new PluginLog(LoggerFactory.getLogger("test")));
        await(database.open());
        players = new SqlPlayerRepository(database);
    }

    @AfterEach
    void close() {
        database.close();
    }

    @Test
    void everythingIsStoredAndUpdated() throws Exception {
        PlayerRecord first = player("Steve", 12, 100_000L);
        await(players.save(List.of(first)));
        assertEquals(first, await(players.find(first.uniqueId())).orElseThrow());

        PlayerRecord changed = new PlayerRecord(first.uniqueId(), "Steve_2", 0, 200_000L, 99, 98, 7, 4, 3, 3, 5L, 11,
                1L, 9L);
        await(players.save(List.of(changed)));
        assertEquals(changed, await(players.find(first.uniqueId())).orElseThrow());
        assertTrue(await(players.find(UUID.randomUUID())).isEmpty());
    }

    @Test
    void namesAreFoundInAnyCaseAndTheLatestOwnerWins() throws Exception {
        PlayerRecord old = player("Notch", 0, 1_000L);
        PlayerRecord current = player("notch", 0, 2_000L);
        await(players.save(List.of(old, current)));
        assertEquals(current.uniqueId(), await(players.findByName("NOTCH")).orElseThrow().uniqueId());
        assertTrue(await(players.findByName("Not_h")).isEmpty(), "the underscore must not be a wildcard");
    }

    @Test
    void rankedPlayersAreSortedAndANewSeasonWipesAllOtherRanks() throws Exception {
        List<PlayerRecord> many = new ArrayList<>();
        for (int rank = 300; rank >= 1; rank--) {
            many.add(player("P" + rank, rank, 0L));
        }
        many.add(player("NoRank", 0, 0L));
        await(players.save(many));
        List<PlayerRecord> ranked = await(players.findRanked());
        assertEquals(300, ranked.size());
        assertEquals(1, ranked.getFirst().rank());
        assertEquals(300, ranked.getLast().rank());

        PlayerRecord winner = player("Winner", 1, 0L);
        await(players.replaceRanks(List.of(winner)));
        assertEquals(List.of(winner), await(players.findRanked()));
    }

    @Test
    void swapsNeverCollideInTheDatabase() throws Exception {
        PlayerRecord a = player("A", 5, 0L);
        PlayerRecord b = player("B", 18, 0L);
        await(players.save(List.of(a, b)));
        await(players.save(List.of(withRank(a, 18), withRank(b, 5))));
        assertEquals(List.of("B", "A"), await(players.findRanked()).stream().map(PlayerRecord::name).toList());
    }

    @Test
    void settingsAreStored() throws Exception {
        SettingsRepository settings = new SettingsRepository(database);
        await(settings.save(Map.of("season.number", "3", "season.running", "true")));
        await(settings.save(Map.of("season.number", "4")));
        Map<String, String> stored = await(settings.loadAll());
        assertEquals("4", stored.get("season.number"));
        assertEquals("true", stored.get("season.running"));
    }

    @Test
    void waitingWritesAreFinishedBeforeClosing() throws Exception {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            PlayerRecord record = player("Q" + i, i + 1, 0L);
            ids.add(record.uniqueId());
            players.save(List.of(record));
        }
        database.close();
        open();
        for (UUID id : ids) {
            assertTrue(await(players.find(id)).isPresent());
        }
    }

    @Test
    void aClosedDatabaseReportsAnError() {
        database.close();
        CompletableFuture<?> result = players.find(UUID.randomUUID());
        boolean failed = false;
        try {
            result.get(5, TimeUnit.SECONDS);
        } catch (ExecutionException expected) {
            failed = true;
        } catch (Exception other) {
            throw new AssertionError(other);
        }
        assertTrue(failed);
        assertFalse(result.isCancelled());
    }

    private static PlayerRecord player(String name, int rank, long lastSeen) {
        return new PlayerRecord(UUID.randomUUID(), name, rank, 123_456L, 10, 20, 3, 2, 1, rank, 1_000L, 15, 500L,
                lastSeen);
    }

    private static PlayerRecord withRank(PlayerRecord old, int rank) {
        return new PlayerRecord(old.uniqueId(), old.name(), rank, old.playtimeMillis(), old.kills(), old.deaths(),
                old.totalSwaps(), old.ranksStolen(), old.ranksLost(), old.bestRank(), old.lastRankChange(),
                old.preferences(), old.firstSeen(), old.lastSeen());
    }

    private static <T> T await(CompletableFuture<T> future) throws Exception {
        return future.get(10, TimeUnit.SECONDS);
    }
}
