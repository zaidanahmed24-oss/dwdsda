package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;

/**
 * The {@code extra-inventory} section.
 *
 * @param showLockedSlots  whether all 54 slots are shown, with locked ones marked
 * @param saveDelaySeconds time between moving an item and saving it
 * @param savePlayerData   whether the normal inventory is saved together with the extra inventory
 */
public record InventorySettings(boolean showLockedSlots, int saveDelaySeconds, boolean savePlayerData) {

    static InventorySettings read(SectionReader in) {
        return new InventorySettings(in.flag("show-locked-slots"), in.integer("save-delay-seconds", 1, 60),
                in.flag("save-player-data"));
    }
}
