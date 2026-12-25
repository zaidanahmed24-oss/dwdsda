package dev.tieredsmp;

import dev.tieredsmp.inventory.SqlInventoryRepository;
import dev.tieredsmp.player.PlayerRecord;
import dev.tieredsmp.player.SqlPlayerRepository;
import dev.tieredsmp.storage.DatabaseManager;
import dev.tieredsmp.storage.SqliteDialect;
import dev.tieredsmp.util.PluginLog;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.bukkit.inventory.ItemStack;
import org.slf4j.LoggerFactory;

/** Reads a database file after the plugin has stopped, the way the next server start would do it. */
final class DatabaseReader implements AutoCloseable {

    private final DatabaseManager database;

    DatabaseReader(Path file) throws Exception {
        database = new DatabaseManager(new SqliteDialect(file), "tieredsmp_",
                new PluginLog(LoggerFactory.getLogger("test")));
        database.open().get(10, TimeUnit.SECONDS);
    }

    Optional<PlayerRecord> player(UUID id) throws Exception {
        return new SqlPlayerRepository(database).find(id).get(10, TimeUnit.SECONDS);
    }

    ItemStack[] extraInventory(UUID id) throws Exception {
        return new SqlInventoryRepository(database).load(id).get(10, TimeUnit.SECONDS);
    }

    @Override
    public void close() {
        database.close();
    }
}
