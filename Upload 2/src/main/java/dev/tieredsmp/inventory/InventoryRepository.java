package dev.tieredsmp.inventory;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Stores the content of extra inventories. All methods return at once, the work happens in the background. */
public interface InventoryRepository {

    /**
     * Loads an inventory.
     *
     * @param owner the player
     * @return all 54 slots, {@code null} for empty ones. Fails if the stored data cannot be read, so that broken data
     *         is never mistaken for an empty inventory.
     */
    @NotNull CompletableFuture<@Nullable ItemStack[]> load(@NotNull UUID owner);

    /**
     * Stores an inventory.
     *
     * @param owner    the player
     * @param contents all 54 slots. The array and its items must not be changed any more.
     * @return completes when the content is stored
     */
    @NotNull CompletableFuture<Void> save(@NotNull UUID owner, @Nullable ItemStack @NotNull [] contents);
}
