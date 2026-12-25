package dev.tieredsmp.api;

import java.util.UUID;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Called on the main thread after a player's rank changed. The player may be offline.
 *
 * <p>During the slot machine animation the player does not know the new rank yet. Listeners that show the rank should
 * use {@link PlayerRankRevealEvent} while {@link #isHidden()} is {@code true}.
 */
public class PlayerRankChangeEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerId;
    private final String playerName;
    private final int oldRank;
    private final int newRank;
    private final RankChangeCause cause;
    private final boolean hidden;

    /**
     * Creates the event.
     *
     * @param playerId   the player
     * @param playerName the player's last known name
     * @param oldRank    the rank before the change, 0 for none
     * @param newRank    the rank after the change, 0 for none
     * @param cause      why the rank changed
     * @param hidden     whether the player does not know the new rank yet
     */
    public PlayerRankChangeEvent(@NotNull UUID playerId, @NotNull String playerName, int oldRank, int newRank,
                                 @NotNull RankChangeCause cause, boolean hidden) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.oldRank = oldRank;
        this.newRank = newRank;
        this.cause = cause;
        this.hidden = hidden;
    }

    /**
     * Returns the player. The player may be offline.
     *
     * @return the player's id
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Returns the player's name.
     *
     * @return the last known name
     */
    public @NotNull String getPlayerName() {
        return playerName;
    }

    /**
     * Returns the rank before the change.
     *
     * @return the rank, or 0 if the player had none
     */
    public int getOldRank() {
        return oldRank;
    }

    /**
     * Returns the rank after the change.
     *
     * @return the rank, or 0 if the player has none
     */
    public int getNewRank() {
        return newRank;
    }

    /**
     * Returns why the rank changed.
     *
     * @return the cause
     */
    public @NotNull RankChangeCause getCause() {
        return cause;
    }

    /**
     * Checks whether the slot machine still has to show the new rank to the player.
     *
     * @return {@code true} if a {@link PlayerRankRevealEvent} will follow
     */
    public boolean isHidden() {
        return hidden;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    /**
     * Required by Bukkit for every event.
     *
     * @return the listeners of this event
     */
    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
