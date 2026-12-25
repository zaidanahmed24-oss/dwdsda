package dev.tieredsmp.inventory;

import dev.tieredsmp.bonus.RankBonus;
import java.util.List;
import java.util.UUID;
import java.util.function.IntFunction;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The loaded extra inventory of one player.
 *
 * <p>There are always 54 slots of content, no matter how many the player can use at the moment. The menu shows the
 * usable slots directly. Locked slots show a placeholder while their real content waits in {@link #contents}. That is
 * why items can never get lost when a rank changes.
 *
 * <p>Everyone who looks at the same extra inventory (the owner and admins) shares one menu, so nobody can work with an
 * outdated copy.
 */
final class ExtraInventory implements InventoryHolder {

    private final UUID owner;
    private final ItemStack[] contents;
    private @Nullable Inventory menu;
    private int usableSlots;
    private boolean changed;
    private boolean saveScheduled;
    private int runningSaves;

    /**
     * Creates the inventory.
     *
     * @param owner    the player it belongs to
     * @param contents the stored items of all 54 slots
     */
    ExtraInventory(@NotNull UUID owner, @Nullable ItemStack @NotNull [] contents) {
        this.owner = owner;
        this.contents = contents;
    }

    @NotNull UUID owner() {
        return owner;
    }

    @Override
    public @NotNull Inventory getInventory() {
        if (menu == null) {
            throw new IllegalStateException("The menu has not been opened yet");
        }
        return menu;
    }

    /**
     * Creates the menu.
     *
     * @param title       the title
     * @param slots       number of slots the owner can use
     * @param size        number of slots of the menu
     * @param placeholder creates the item for a locked slot
     * @return the menu with all usable items in it
     */
    @NotNull Inventory createMenu(@NotNull Component title, int slots, int size,
                                  @NotNull IntFunction<ItemStack> placeholder) {
        usableSlots = slots;
        Inventory created = Bukkit.createInventory(this, size, title);
        for (int slot = 0; slot < size; slot++) {
            created.setItem(slot, slot < slots ? contents[slot] : placeholder.apply(slot));
        }
        menu = created;
        return created;
    }

    /**
     * Checks whether a menu belongs to this inventory.
     *
     * @param inventory the upper part of an open menu
     * @return {@code true} if it shows these items
     */
    boolean isShownBy(@NotNull Inventory inventory) {
        return menu == inventory;
    }

    /**
     * Checks whether somebody is looking at the inventory.
     *
     * @return {@code true} if the menu is open
     */
    boolean isViewed() {
        return menu != null && !menu.getViewers().isEmpty();
    }

    /**
     * Returns everyone who is looking at the inventory.
     *
     * @return a copy of the list, so viewers can be sent away while going through it
     */
    @NotNull List<HumanEntity> viewers() {
        return menu == null ? List.of() : List.copyOf(menu.getViewers());
    }

    /**
     * Checks whether a slot of the menu is locked.
     *
     * @param rawSlot the slot as reported by a click
     * @return {@code true} for locked slots, {@code false} for usable ones and for the viewer's own inventory
     */
    boolean isLocked(int rawSlot) {
        return menu != null && rawSlot >= usableSlots && rawSlot < menu.getSize();
    }

    int usableSlots() {
        return usableSlots;
    }

    /**
     * Returns the stored item of a slot.
     *
     * @param slot the slot from 0 to 53
     * @return the item, or {@code null} if the slot is empty
     */
    @Nullable ItemStack stored(int slot) {
        return contents[slot];
    }

    /**
     * Counts the items in storage.
     *
     * @return the number of slots that are not empty
     */
    int storedCount() {
        int count = 0;
        for (ItemStack item : contents) {
            count += item == null ? 0 : 1;
        }
        return count;
    }

    /** Takes over what the viewers did in the usable slots. Locked slots keep their stored items. */
    void readMenu() {
        if (menu == null) {
            return;
        }
        for (int slot = 0; slot < Math.min(usableSlots, menu.getSize()); slot++) {
            ItemStack item = menu.getItem(slot);
            contents[slot] = item == null || item.isEmpty() ? null : item.clone();
        }
    }

    /**
     * Copies all items for the database thread.
     *
     * @return independent copies of all 54 slots
     */
    @Nullable ItemStack @NotNull [] snapshot() {
        ItemStack[] copy = new ItemStack[RankBonus.MAX_INVENTORY_SLOTS];
        for (int slot = 0; slot < copy.length; slot++) {
            copy[slot] = contents[slot] == null ? null : contents[slot].clone();
        }
        return copy;
    }

    boolean isChanged() {
        return changed;
    }

    void setChanged(boolean changed) {
        this.changed = changed;
    }

    boolean isSaveScheduled() {
        return saveScheduled;
    }

    void setSaveScheduled(boolean scheduled) {
        this.saveScheduled = scheduled;
    }

    void saveStarted() {
        runningSaves++;
    }

    void saveFinished() {
        runningSaves--;
    }

    /**
     * Checks whether the inventory can be removed from memory.
     *
     * @return {@code true} if nobody looks at it and everything is stored
     */
    boolean canBeUnloaded() {
        return !isViewed() && !changed && runningSaves == 0;
    }
}
