package dev.tieredsmp.effect;

import java.util.Locale;
import org.jetbrains.annotations.NotNull;

/** Every moment that has particles. The names match the entries of the {@code particles} section. */
public enum ParticleCue {
    INTRO_RING,
    MACHINE_AURA,
    WIN_BURST,
    WIN_HELIX,
    VANILLA_PUFF,
    RANK_STOLEN,
    RANK_STOLEN_HELIX,
    RANK_LOST;

    private final String configKey = name().toLowerCase(Locale.ROOT).replace('_', '-');

    /**
     * Returns the name of the entry in the config.
     *
     * @return for example {@code win-burst}
     */
    public @NotNull String configKey() {
        return configKey;
    }
}
