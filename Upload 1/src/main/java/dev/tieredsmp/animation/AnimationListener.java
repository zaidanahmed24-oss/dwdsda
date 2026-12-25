package dev.tieredsmp.animation;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.jetbrains.annotations.NotNull;

/** Passes clicks to the slot machines and protects players who are looking at one. */
public final class AnimationListener implements Listener {

    private final AnimationManager animations;

    /**
     * Creates the listener.
     *
     * @param animations knows the running animations
     */
    public AnimationListener(@NotNull AnimationManager animations) {
        this.animations = animations;
    }

    /**
     * Pulls the lever. Nothing can be moved while a machine is open, also not in the player's own inventory.
     *
     * @param event the click
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onClick(@NotNull InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            animations.machineOf(player).filter(machine -> machine.owns(event.getView().getTopInventory()))
                    .ifPresent(machine -> {
                        event.setCancelled(true);
                        machine.handleClick(event.getRawSlot());
                    });
        }
    }

    /**
     * Prevents items from being spread over the machine.
     *
     * @param event the drag
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onDrag(@NotNull InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player && animations.machineOf(player)
                .filter(machine -> machine.owns(event.getView().getTopInventory())).isPresent()) {
            event.setCancelled(true);
        }
    }

    /**
     * Continues the show in the title when a player closes the machine.
     *
     * @param event the closed menu
     */
    @EventHandler
    public void onClose(@NotNull InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            animations.machineOf(player).filter(machine -> machine.owns(event.getInventory()))
                    .ifPresent(machine -> machine.handleClose(event.getReason() == InventoryCloseEvent.Reason.PLAYER));
        }
    }

    /**
     * Keeps players alive who cannot see what happens around them. In return they cannot hurt other players, or a
     * running machine would be a way to fight without any risk.
     *
     * @param event the damage
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(@NotNull EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim) || event.getCause() == EntityDamageEvent.DamageCause.VOID
                || event.getCause() == EntityDamageEvent.DamageCause.KILL) {
            return;
        }
        // For arrows and thrown potions this is the player who shot them.
        boolean attackerIsProtected = event.getDamageSource().getCausingEntity() instanceof Player attacker
                && animations.isProtected(attacker);
        if (attackerIsProtected || animations.isProtected(victim)) {
            event.setCancelled(true);
        }
    }
}
