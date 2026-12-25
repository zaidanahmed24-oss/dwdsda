package dev.tieredsmp.gui;

import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.effect.EffectPlayer;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.util.PluginLog;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Opens menus, passes clicks to them and keeps live menus up to date. */
public final class GuiManager implements Listener {

    private static final long REFRESH_TICKS = 20L;

    private final Plugin plugin;
    private final EffectPlayer effects;
    private final PluginLog log;
    private final Map<UUID, Menu> openMenus = new HashMap<>();
    private @Nullable BukkitTask refreshTask;

    /**
     * Creates the manager.
     *
     * @param plugin  owner of the tasks
     * @param config  the settings
     * @param effects plays sounds
     * @param log     the logger
     */
    public GuiManager(@NotNull Plugin plugin, @NotNull ConfigManager config, @NotNull EffectPlayer effects,
                      @NotNull PluginLog log) {
        this.plugin = plugin;
        this.effects = effects;
        this.log = log;
        config.onChange(changed -> List.copyOf(openMenus.values()).forEach(this::redraw));
    }

    /**
     * Opens a menu for its viewer.
     *
     * @param menu the menu
     */
    public void open(@NotNull Menu menu) {
        Player viewer = menu.viewer;
        boolean isFirst = !openMenus.containsKey(viewer.getUniqueId());
        menu.redraw();
        viewer.openInventory(menu.getInventory());
        openMenus.put(viewer.getUniqueId(), menu);
        if (isFirst) {
            effects.play(viewer, SoundCue.MENU_OPEN);
        }
        if (menu.isLive() && refreshTask == null) {
            refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, this::refreshLiveMenus, REFRESH_TICKS,
                    REFRESH_TICKS);
        }
    }

    /**
     * Draws a menu again after something it shows has changed.
     *
     * @param menu the menu, nothing happens if it is not open any more
     */
    public void redrawIfOpen(@NotNull Menu menu) {
        if (openMenus.get(menu.viewer.getUniqueId()) == menu) {
            redraw(menu);
        }
    }

    /** Closes all menus. Called while the plugin is stopping. */
    public void closeAll() {
        List<Menu> menus = List.copyOf(openMenus.values());
        openMenus.clear();
        menus.forEach(menu -> menu.viewer.closeInventory());
        stopRefreshing();
    }

    /**
     * Runs the action of a clicked item. Nothing can be moved while a menu is open.
     *
     * @param event the click
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onClick(@NotNull InventoryClickEvent event) {
        Menu menu = menuOf(event.getWhoClicked());
        if (menu == null || event.getView().getTopInventory() != menu.getInventory()) {
            return;
        }
        event.setCancelled(true);
        int slot = event.getRawSlot();
        ClickType click = event.getClick();
        // A double click is sent in addition to the two normal clicks before it.
        if (click == ClickType.DOUBLE_CLICK || !menu.hasAction(slot)) {
            return;
        }
        effects.play(menu.viewer, SoundCue.MENU_CLICK);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (openMenus.get(menu.viewer.getUniqueId()) == menu) {
                menu.click(slot, click);
            }
        });
    }

    /**
     * Prevents items from being spread over a menu.
     *
     * @param event the drag
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onDrag(@NotNull InventoryDragEvent event) {
        Menu menu = menuOf(event.getWhoClicked());
        if (menu != null && event.getView().getTopInventory() == menu.getInventory()) {
            event.setCancelled(true);
        }
    }

    /**
     * Forgets a closed menu.
     *
     * @param event the closed menu
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(@NotNull InventoryCloseEvent event) {
        Menu menu = menuOf(event.getPlayer());
        if (menu != null && event.getInventory() == menu.getInventory()) {
            openMenus.remove(event.getPlayer().getUniqueId());
        }
    }

    /**
     * Closes the inventory of a leaving player for admins who are looking at it. The server saves the player right
     * after this event, so items they take out later would exist twice.
     *
     * @param event the player who left
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        Player owner = event.getPlayer();
        for (Inventory inventory : List.of(owner.getInventory(), owner.getEnderChest())) {
            List.copyOf(inventory.getViewers()).stream().filter(viewer -> !viewer.equals(owner))
                    .forEach(HumanEntity::closeInventory);
        }
    }

    private @Nullable Menu menuOf(HumanEntity player) {
        return openMenus.get(player.getUniqueId());
    }

    private void refreshLiveMenus() {
        List<Menu> live = openMenus.values().stream().filter(Menu::isLive).toList();
        if (live.isEmpty()) {
            stopRefreshing();
        } else {
            live.forEach(this::redraw);
        }
    }

    private void redraw(Menu menu) {
        try {
            menu.redraw();
        } catch (RuntimeException broken) {
            log.error("A menu could not be drawn and was closed", broken);
            menu.viewer.closeInventory();
        }
    }

    private void stopRefreshing() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
    }
}
