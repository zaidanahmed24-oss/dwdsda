package dev.tieredsmp.player;

import java.util.Locale;
import org.jetbrains.annotations.NotNull;

/** Things a player can switch off for themselves. They are stored together as one number, one bit each. */
public enum PlayerPreference {

    /** Sounds made by the plugin. */
    SOUNDS,
    /** Particles made by the plugin. */
    PARTICLES,
    /** Titles in the middle of the screen. */
    TITLES,
    /** Boss bars and action bars. */
    BARS;

    /** All preferences switched on. Must match the column default in the SQL files. */
    public static final int ALL = (1 << values().length) - 1;

    private final String configKey = name().toLowerCase(Locale.ROOT);

    /**
     * Returns the name of the menu item for this preference.
     *
     * @return for example {@code sounds}
     */
    public @NotNull String configKey() {
        return configKey;
    }

    int bit() {
        return 1 << ordinal();
    }
}
