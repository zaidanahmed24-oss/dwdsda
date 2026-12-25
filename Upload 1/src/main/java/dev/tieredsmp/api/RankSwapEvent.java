package dev.tieredsmp.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Called on the main thread before a kill swaps the ranks of two players. Cancel it to keep the ranks as they are. */
public class RankSwapEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player killer;
    private final Player victim;
    private final int killerRank;
    private final int victimRank;
    private boolean cancelled;

    /**
     * Creates the event.
     *
     * @param killer     the player who will get the victim's rank
     * @param victim     the player who will get the killer's rank
     * @param killerRank the killer's current rank, 0 for none
     * @param victimRank the victim's current rank, 0 for none
     */
    public RankSwapEvent(@NotNull Player killer, @NotNull Player victim, int killerRank, int victimRank) {
        this.killer = killer;
        this.victim = victim;
        this.killerRank = killerRank;
        this.victimRank = victimRank;
    }

    /**
     * Returns the player who killed.
     *
     * @return the killer
     */
    public @NotNull Player getKiller() {
        return killer;
    }

    /**
     * Returns the player who died.
     *
     * @return the victim
     */
    public @NotNull Player getVictim() {
        return victim;
    }

    /**
     * Returns the rank the victim is about to get.
     *
     * @return the killer's rank before the swap, 0 for none
     */
    public int getKillerRank() {
        return killerRank;
    }

    /**
     * Returns the rank the killer is about to get.
     *
     * @return the victim's rank before the swap
     */
    public int getVictimRank() {
        return victimRank;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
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
