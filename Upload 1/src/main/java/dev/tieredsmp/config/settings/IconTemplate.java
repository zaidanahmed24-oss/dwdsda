package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

/**
 * An item of a menu as it is written in the config. Name and lore are MiniMessage texts with placeholders.
 *
 * @param slots    where the item is placed, empty if the menu decides that itself
 * @param material the item type
 * @param name     the item name, empty for an item without a tooltip
 * @param lore     the lines below the name
 * @param glow     whether the item has an enchanted shine
 */
public record IconTemplate(@NotNull List<Integer> slots, @NotNull Material material, @NotNull String name,
                           @NotNull List<String> lore, boolean glow) {

    static IconTemplate read(SectionReader in) {
        List<Integer> slots = new ArrayList<>();
        for (String slot : in.lines("slot")) {
            if (slot.matches("[0-9]|[1-4][0-9]|5[0-3]")) {
                slots.add(Integer.parseInt(slot));
            } else {
                in.report("slot", slot, "a number from 0 to 53");
            }
        }
        return new IconTemplate(List.copyOf(slots), in.has("material") ? in.material("material") : Material.PAPER,
                in.text("name"), in.lines("lore"), in.flag("glow"));
    }

    /**
     * Returns the first configured slot.
     *
     * @return the slot, or -1 if none is configured
     */
    public int slot() {
        return slots.isEmpty() ? -1 : slots.getFirst();
    }

    /**
     * Copies the template with another item type.
     *
     * @param newMaterial the item type
     * @return the copy
     */
    public @NotNull IconTemplate withMaterial(@NotNull Material newMaterial) {
        return new IconTemplate(slots, newMaterial, name, lore, glow);
    }

    /**
     * Copies the template with other lines below the name.
     *
     * @param newLore the lines
     * @return the copy
     */
    public @NotNull IconTemplate withLore(@NotNull List<String> newLore) {
        return new IconTemplate(slots, material, name, List.copyOf(newLore), glow);
    }
}
