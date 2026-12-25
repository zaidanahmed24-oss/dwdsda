package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/**
 * The {@code rank-swap} section.
 *
 * @param enabled         whether kills swap ranks
 * @param mode            which kills swap ranks
 * @param cooldownSeconds time until the same two players can swap again, 0 for no limit
 * @param disabledWorlds  names of worlds without swaps
 * @param stealReward     money for stealing a better rank
 */
public record SwapSettings(boolean enabled, @NotNull Mode mode, int cooldownSeconds,
                           @NotNull Set<String> disabledWorlds, double stealReward) {

    /** Which kills swap ranks. */
    public enum Mode {
        /** Every kill in which at least one player has a special rank. */
        ALWAYS,
        /** Only kills that give the killer a better rank. */
        UPGRADE_ONLY
    }

    static SwapSettings read(SectionReader in) {
        return new SwapSettings(in.flag("enabled"), in.constant("mode", Mode.class),
                in.integer("same-players-cooldown-seconds", 0, 604_800), Set.copyOf(in.lines("disabled-worlds")),
                in.decimal("steal-reward", 0, 1_000_000_000));
    }
}
