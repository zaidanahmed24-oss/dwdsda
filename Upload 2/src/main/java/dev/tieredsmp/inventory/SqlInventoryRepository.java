package dev.tieredsmp.inventory;

import dev.tieredsmp.bonus.RankBonus;
import dev.tieredsmp.storage.DatabaseManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Stores extra inventories in the {@code inventories} table.
 *
 * <p>Items are stored in Paper's own binary format. It contains the Minecraft version, so the server converts old items
 * by itself after an update.
 */
public final class SqlInventoryRepository implements InventoryRepository {

    private final DatabaseManager database;
    private final String select;
    private final String upsert;

    /**
     * Creates the repository.
     *
     * @param database runs the statements
     */
    public SqlInventoryRepository(@NotNull DatabaseManager database) {
        this.database = database;
        String table = database.table("inventories");
        this.select = "SELECT contents FROM " + table + " WHERE uuid = ?";
        this.upsert = database.dialect().upsert(table, "uuid", List.of("contents", "updated_at"));
    }

    @Override
    public @NotNull CompletableFuture<@Nullable ItemStack[]> load(@NotNull UUID owner) {
        return database.read("load extra inventory of " + owner, connection -> {
            try (PreparedStatement statement = connection.prepareStatement(select)) {
                statement.setString(1, owner.toString());
                try (ResultSet rows = statement.executeQuery()) {
                    return rows.next() ? decode(rows.getBytes("contents"))
                            : new ItemStack[RankBonus.MAX_INVENTORY_SLOTS];
                }
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> save(@NotNull UUID owner, @Nullable ItemStack @NotNull [] contents) {
        long now = System.currentTimeMillis();
        return database.write("save extra inventory of " + owner, connection -> {
            try (PreparedStatement statement = connection.prepareStatement(upsert)) {
                statement.setString(1, owner.toString());
                // Turning items into bytes is slow for full shulker boxes, so it is not done on the main thread.
                statement.setBytes(2, ItemStack.serializeItemsAsBytes(contents));
                statement.setLong(3, now);
                statement.executeUpdate();
            }
        });
    }

    private static ItemStack[] decode(byte[] bytes) {
        ItemStack[] stored = ItemStack.deserializeItemsFromBytes(bytes);
        for (int i = 0; i < stored.length; i++) {
            if (stored[i].isEmpty()) {
                stored[i] = null;
            }
        }
        return Arrays.copyOf(stored, RankBonus.MAX_INVENTORY_SLOTS);
    }
}
