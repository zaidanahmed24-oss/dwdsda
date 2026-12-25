package dev.tieredsmp.gui;

import dev.tieredsmp.player.PlayerProfile;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/**
 * The player shown on a player head.
 *
 * @param id   the player
 * @param name the player's name
 */
public record PlayerFace(@NotNull UUID id, @NotNull String name) {

    /**
     * Creates the face of a known player.
     *
     * @param profile the player's data
     * @return the face
     */
    public static @NotNull PlayerFace of(@NotNull PlayerProfile profile) {
        return new PlayerFace(profile.uniqueId(), profile.name());
    }
}
