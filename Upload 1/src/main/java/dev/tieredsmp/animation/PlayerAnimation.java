package dev.tieredsmp.animation;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** An animation that runs for a single player. The {@link AnimationManager} moves it forward once per tick. */
public interface PlayerAnimation {

    /**
     * Returns who sees the animation.
     *
     * @return the player
     */
    @NotNull Player player();

    /**
     * Shows the next frame.
     *
     * @return {@code false} when the animation is over
     */
    boolean tick();

    /**
     * Ends the animation at once. Everything it would have done at the end is done now, and everything it shows is
     * removed. Called when the player leaves or the plugin stops.
     */
    void finishNow();

    /**
     * Checks whether the player must not take damage right now.
     *
     * @return {@code true} if damage is prevented
     */
    default boolean protectsPlayer() {
        return false;
    }
}
