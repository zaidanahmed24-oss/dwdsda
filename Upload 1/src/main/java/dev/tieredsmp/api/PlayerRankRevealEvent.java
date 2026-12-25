package dev.tieredsmp.api;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Called on the main thread when the slot machine shows a player their new rank. Now the bonuses are active. */
public class PlayerRankRevealEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final int rank;

    /**
     * Creates the event.
     *
     * @param player the player
     * @param rank   the new rank, 0 for none
     */
    public PlayerRankRevealEvent(@NotNull Player player, int rank) {
        super(player);
        this.rank = rank;
    }

    /**
     * Returns the new rank.
     *
     * @return the rank
     */
    public int getRank() {
        return rank;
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
