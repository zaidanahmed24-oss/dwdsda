package dev.tieredsmp.player;

import dev.tieredsmp.animation.AnimationManager;
import dev.tieredsmp.bonus.BonusManager;
import dev.tieredsmp.display.RankDisplayManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

/** Loads player data when somebody joins and cleans everything up when somebody leaves. */
public final class ConnectionListener implements Listener {

    private final ProfileManager profiles;
    private final AnimationManager animations;
    private final BonusManager bonuses;
    private final RankDisplayManager display;

    /**
     * Creates the listener.
     *
     * @param profiles   player data
     * @param animations slot machines
     * @param bonuses    bonuses
     * @param display    tab list and name tags
     */
    public ConnectionListener(@NotNull ProfileManager profiles, @NotNull AnimationManager animations,
                              @NotNull BonusManager bonuses, @NotNull RankDisplayManager display) {
        this.profiles = profiles;
        this.animations = animations;
        this.bonuses = bonuses;
        this.display = display;
    }

    /**
     * Loads the data while the player is still connecting. This event has its own thread, so waiting for the database
     * here does not slow the server down.
     *
     * @param event the login
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onLogin(@NotNull AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() == AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            profiles.prepareLogin(event.getUniqueId());
        }
    }

    /**
     * Starts the session. Runs first, so other plugins can already use placeholders when they greet the player.
     *
     * @param event the join
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        profiles.handleJoin(event.getPlayer());
    }

    /**
     * Ends everything that belongs to the player. The order matters: a running slot machine has to reveal the rank
     * before the data is saved.
     *
     * @param event the quit
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        Player player = event.getPlayer();
        animations.handleQuit(player);
        bonuses.handleQuit(player);
        display.handleQuit(player);
        profiles.handleQuit(player);
    }
}
