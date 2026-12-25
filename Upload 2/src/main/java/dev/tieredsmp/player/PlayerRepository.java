package dev.tieredsmp.player;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/** Stores player data. All methods return at once, the work happens in the background. */
public interface PlayerRepository {

    /**
     * Loads one player.
     *
     * @param uniqueId the player
     * @return the data, or empty if the player is unknown
     */
    @NotNull CompletableFuture<Optional<PlayerRecord>> find(@NotNull UUID uniqueId);

    /**
     * Loads one player by name. Upper and lower case do not matter.
     *
     * @param name the last known name
     * @return the data, or empty if nobody with this name has joined
     */
    @NotNull CompletableFuture<Optional<PlayerRecord>> findByName(@NotNull String name);

    /**
     * Loads everyone who has a rank.
     *
     * @return the data, best rank first
     */
    @NotNull CompletableFuture<List<PlayerRecord>> findRanked();

    /**
     * Stores players. Either all of them are stored or none.
     *
     * @param players the data
     * @return completes when the data is stored
     */
    @NotNull CompletableFuture<Void> save(@NotNull Collection<PlayerRecord> players);

    /**
     * Removes all ranks and stores new ones in a single step, so a crash can never leave a mix of two seasons.
     *
     * @param players the players with a changed rank
     * @return completes when the data is stored
     */
    @NotNull CompletableFuture<Void> replaceRanks(@NotNull Collection<PlayerRecord> players);
}
