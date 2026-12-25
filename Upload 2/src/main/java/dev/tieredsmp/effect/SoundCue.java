package dev.tieredsmp.effect;

import java.util.Locale;
import org.jetbrains.annotations.NotNull;

/** Every moment that has a sound. The names match the entries of the {@code sounds} section. */
public enum SoundCue {
    INTRO_START,
    INTRO_COUNT,
    MACHINE_POWER_ON,
    LEVER_READY,
    LEVER_PULL,
    REEL_TICK,
    REEL_STOP,
    SUSPENSE,
    SPECIAL_GUARANTEED,
    SPECIAL_LOST,
    FINALE,
    RANK_STOLEN,
    RANK_LOST,
    RANK_SWAP_EVERYONE,
    RANK_CHANGED,
    MENU_OPEN,
    MENU_CLICK,
    MENU_TOGGLE,
    MENU_ERROR,
    EINV_OPEN,
    EINV_CLOSE;

    private final String configKey = name().toLowerCase(Locale.ROOT).replace('_', '-');

    /**
     * Returns the name of the entry in the config.
     *
     * @return for example {@code reel-stop}
     */
    public @NotNull String configKey() {
        return configKey;
    }
}
