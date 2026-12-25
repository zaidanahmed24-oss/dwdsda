package dev.tieredsmp.inventory;

import dev.tieredsmp.api.PlayerRankChangeEvent;
import dev.tieredsmp.api.PlayerRankRevealEvent;
import dev.tieredsmp.bonus.BonusManager;
import dev.tieredsmp.bonus.RankBonus;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.MenuTemplate;
import dev.tieredsmp.effect.EffectPlayer;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.gui.ItemFactory;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerProfile;
import dev.tieredsmp.player.ProfileManager;
import dev.tieredsmp.rank.RankFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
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
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Opens, protects and saves the extra inventories behind {@code /einv}.
 *
 * <p>Three rules keep items safe:
 * <ul>
 *   <li>An inventory is removed from memory only after its content was stored. If the database is not reachable, the
 *       content stays in memory and every automatic save tries again.</li>
 *   <li>Data that cannot be read is never replaced. The inventory simply does not open.</li>
 *   <li>The player's normal inventory is saved at the same moment, so both places fit together after a server
 *       crash.</li>
 * </ul>
 */
public final class InventoryManager implements Listener {

    private static final int SLOTS_PER_ROW = 9;
    private static final int TICKS_PER_SECOND = 20;

    private final Plugin plugin;
    private final ConfigManager config;
    private final InventoryRepository repository;
    private final ProfileManager profiles;
    private final BonusManager bonuses;
    private final RankFormatter formatter;
    private final MessageService messages;
    private final ItemFactory items;
    private final EffectPlayer effects;
    private final Executor mainThread;

    private final Map<UUID, ExtraInventory> loaded = new HashMap<>();
    private final Map<UUID, CompletableFuture<Optional<ExtraInventory>>> loading = new HashMap<>();

    /**
     * Creates the manager.
     *
     * @param plugin     owner of delayed tasks
     * @param config     the settings
     * @param repository stores the items
     * @param profiles   player data
     * @param bonuses    knows how many slots a player can use
     * @param formatter  writes ranks
     * @param messages   sends messages
     * @param items      creates placeholders
     * @param effects    plays sounds
     * @param mainThread runs changes to the game
     */
    public InventoryManager(@NotNull Plugin plugin, @NotNull ConfigManager config,
                            @NotNull InventoryRepository repository, @NotNull ProfileManager profiles,
                            @NotNull BonusManager bonuses, @NotNull RankFormatter formatter,
                            @NotNull MessageService messages, @NotNull ItemFactory items,
                            @NotNull EffectPlayer effects, @NotNull Executor mainThread) {
        this.plugin = plugin;
        this.config = config;
        this.repository = repository;
        this.profiles = profiles;
        this.bonuses = bonuses;
        this.formatter = formatter;
        this.messages = messages;
        this.items = items;
        this.effects = effects;
        this.mainThread = mainThread;
        config.onChange(changed -> List.copyOf(loaded.keySet()).forEach(this::closeIfSlotsChanged));
    }

    /**
     * Opens a player's own extra inventory.
     *
     * @param player the player
     */
    public void openOwn(@NotNull Player player) {
        if (!config.current().bonuses().extraInventory().enabled()) {
            messages.send(player, Message.EINV_DISABLED);
            return;
        }
        Optional<PlayerProfile> profile = profiles.of(player);
        if (profile.isEmpty()) {
            messages.send(player, Message.DATA_LOADING);
            return;
        }
        withInventory(player, profile.get(), inventory -> {
            int slots = bonuses.of(profile.get()).inventorySlots();
            if (slots > 0) {
                show(player, profile.get(), inventory, slots);
            } else {
                tellRequiredRank(player, inventory.storedCount());
                unloadLater(inventory);
            }
        });
    }

    /**
     * Opens the extra inventory of any player for an admin. The owner may be offline.
     *
     * @param admin who looks at it
     * @param owner whose inventory it is
     */
    public void openFor(@NotNull Player admin, @NotNull PlayerProfile owner) {
        withInventory(admin, owner, inventory -> {
            int slots = bonuses.of(owner).inventorySlots();
            if (slots == 0) {
                messages.send(admin, Message.EINV_VIEWING_EMPTY, Tags.text("player", owner.name()));
            }
            show(admin, owner, inventory, slots);
        });
    }

    /**
     * Counts the inventories in memory.
     *
     * @return the number of inventories
     */
    public int loadedCount() {
        return loaded.size();
    }

    /** Stores every inventory with unsaved changes. Called by the automatic save. */
    public void saveChanged() {
        for (ExtraInventory inventory : List.copyOf(loaded.values())) {
            if (inventory.isChanged()) {
                save(inventory);
            } else {
                unloadIfIdle(inventory);
            }
        }
    }

    /** Stores and closes everything. Called while the plugin is stopping. */
    public void shutdown() {
        for (ExtraInventory inventory : List.copyOf(loaded.values())) {
            inventory.readMenu();
            if (inventory.isChanged()) {
                inventory.setChanged(false);
                repository.save(inventory.owner(), inventory.snapshot());
            }
            inventory.viewers().forEach(HumanEntity::closeInventory);
        }
        loaded.clear();
    }

    /** Runs an action as soon as the inventory is loaded. Two requests at the same time share one inventory. */
    private void withInventory(Player viewer, PlayerProfile owner, Consumer<ExtraInventory> action) {
        UUID id = owner.uniqueId();
        ExtraInventory ready = loaded.get(id);
        if (ready != null) {
            action.accept(ready);
            return;
        }
        CompletableFuture<Optional<ExtraInventory>> pending = loading.get(id);
        if (pending == null) {
            pending = new CompletableFuture<>();
            loading.put(id, pending);
            load(id, pending);
        }
        pending.thenAccept(result -> {
            if (result.isEmpty()) {
                messages.send(viewer, Message.EINV_LOAD_FAILED);
            } else if (Bukkit.getPlayer(viewer.getUniqueId()) == viewer) {
                action.accept(result.get());
            } else {
                unloadLater(result.get());
            }
        });
    }

    private void load(UUID owner, CompletableFuture<Optional<ExtraInventory>> result) {
        repository.load(owner).whenCompleteAsync((contents, error) -> {
            loading.remove(owner);
            if (error != null) {
                result.complete(Optional.empty());
                return;
            }
            ExtraInventory inventory = new ExtraInventory(owner, contents);
            loaded.put(owner, inventory);
            result.complete(Optional.of(inventory));
        }, mainThread);
    }

    private void show(Player viewer, PlayerProfile owner, ExtraInventory inventory, int slots) {
        if (inventory.isViewed() && inventory.usableSlots() != slots) {
            // Two menus with the same items would duplicate them, so everyone else has to leave the old one first.
            closeForChange(inventory);
        }
        Inventory menu = inventory.isViewed() ? inventory.getInventory()
                : createMenu(owner, inventory, slots, viewer.getUniqueId().equals(owner.uniqueId()));
        viewer.openInventory(menu);
        effects.play(viewer, SoundCue.EINV_OPEN);
    }

    private Inventory createMenu(PlayerProfile owner, ExtraInventory inventory, int slots, boolean isOwn) {
        MenuTemplate template = config.current().gui().menu("extra-inventory");
        int size = config.current().inventory().showLockedSlots() || slots == 0 ? RankBonus.MAX_INVENTORY_SLOTS
                : (slots + SLOTS_PER_ROW - 1) / SLOTS_PER_ROW * SLOTS_PER_ROW;
        Component title = messages.format(isOwn ? template.title() : template.text("other"),
                Tags.text("slots", slots), Tags.text("player", owner.name()));
        return inventory.createMenu(title, slots, size, slot -> placeholder(template, inventory.stored(slot), slot));
    }

    /** Creates the item for a locked slot. It is never empty, or players could shift-click items into the slot. */
    private ItemStack placeholder(MenuTemplate template, ItemStack stored, int slot) {
        int rank = config.current().bonusTable().worstRankWithSlots(slot + 1);
        TagResolver unlock = Tags.text("unlock", rank == 0 ? "-" : rank);
        return stored == null ? items.create(template.icon("locked"), unlock)
                : items.create(template.icon("locked-with-item"), unlock, Tags.text("amount", stored.getAmount()),
                        Tags.component("item", ItemFactory.nameOf(stored)));
    }

    private void tellRequiredRank(Player player, int storedItems) {
        TagResolver rank = formatter.tags(config.current().bonusTable().worstRankWithSlots(1));
        if (storedItems == 0) {
            messages.send(player, Message.EINV_NO_RANK, rank);
        } else {
            messages.send(player, Message.EINV_NO_RANK_STORED, rank, Tags.text("count", storedItems));
        }
    }

    // ---- Protection of locked slots ---------------------------------------------------------------------------------

    /**
     * Keeps locked slots locked and remembers that something was moved.
     *
     * @param event the click
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(@NotNull InventoryClickEvent event) {
        ExtraInventory inventory = opened(event.getView().getTopInventory());
        if (inventory == null) {
            return;
        }
        boolean inMenu = event.getRawSlot() >= 0 && event.getRawSlot() < event.getView().getTopInventory().getSize();
        if (inventory.isLocked(event.getRawSlot())) {
            event.setCancelled(true);
        } else if (inMenu || event.isShiftClick() || event.getClick() == ClickType.DOUBLE_CLICK) {
            // Shift clicks and double clicks in the player's own inventory can move items into or out of the menu.
            scheduleSave(inventory);
        }
    }

    /**
     * Keeps items from being spread over locked slots.
     *
     * @param event the drag
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(@NotNull InventoryDragEvent event) {
        ExtraInventory inventory = opened(event.getView().getTopInventory());
        if (inventory == null) {
            return;
        }
        if (event.getRawSlots().stream().anyMatch(inventory::isLocked)) {
            event.setCancelled(true);
        } else {
            scheduleSave(inventory);
        }
    }

    /**
     * Saves when the menu is closed.
     *
     * @param event the closed menu
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(@NotNull InventoryCloseEvent event) {
        ExtraInventory inventory = opened(event.getInventory());
        if (inventory == null) {
            return;
        }
        if (event.getPlayer() instanceof Player player) {
            effects.play(player, SoundCue.EINV_CLOSE);
        }
        inventory.readMenu();
        if (!plugin.isEnabled()) {
            return;
        }
        if (event.getReason() == InventoryCloseEvent.Reason.DISCONNECT && inventory.isChanged()) {
            // The server saves the leaving player right after this event, so the extra inventory is saved now as well.
            store(inventory);
        }
        // An item on the cursor only returns to the player's inventory after this event.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (inventory.isChanged()) {
                savePlayer(event.getPlayer());
                save(inventory);
            } else {
                unloadIfIdle(inventory);
            }
        });
    }

    /** Finds the extra inventory behind an open menu, or {@code null} if it is any other kind of inventory. */
    private @Nullable ExtraInventory opened(Inventory top) {
        // The menus are compared directly. Asking a chest for its holder would copy the whole block on every click.
        for (ExtraInventory inventory : loaded.values()) {
            if (inventory.isShownBy(top)) {
                return inventory;
            }
        }
        return null;
    }

    // ---- Rank changes -----------------------------------------------------------------------------------------------

    /**
     * Closes the inventory when the owner's number of slots changes.
     *
     * @param event the change
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onRankChange(@NotNull PlayerRankChangeEvent event) {
        closeIfSlotsChanged(event.getPlayerId());
    }

    /**
     * Closes the inventory when the slot machine reveals a new rank.
     *
     * @param event the reveal
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onRankReveal(@NotNull PlayerRankRevealEvent event) {
        closeIfSlotsChanged(event.getPlayer().getUniqueId());
    }

    /**
     * Closes an open extra inventory if its number of slots is not right any more.
     *
     * @param owner whose inventory is checked
     */
    public void closeIfSlotsChanged(@NotNull UUID owner) {
        ExtraInventory inventory = loaded.get(owner);
        if (inventory == null || !inventory.isViewed()) {
            return;
        }
        int slots = profiles.cached(owner).map(profile -> bonuses.of(profile).inventorySlots()).orElse(0);
        if (slots != inventory.usableSlots()) {
            closeForChange(inventory);
        }
    }

    private void closeForChange(ExtraInventory inventory) {
        int slots = profiles.cached(inventory.owner()).map(profile -> bonuses.of(profile).inventorySlots()).orElse(0);
        for (HumanEntity viewer : inventory.viewers()) {
            viewer.closeInventory();
            messages.send(viewer, Message.EINV_CHANGED, Tags.text("slots", slots));
        }
    }

    // ---- Saving -----------------------------------------------------------------------------------------------------

    private void scheduleSave(ExtraInventory inventory) {
        inventory.setChanged(true);
        if (inventory.isSaveScheduled()) {
            return;
        }
        inventory.setSaveScheduled(true);
        long delay = (long) config.current().inventory().saveDelaySeconds() * TICKS_PER_SECOND;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            inventory.setSaveScheduled(false);
            if (inventory.isChanged()) {
                inventory.viewers().forEach(this::savePlayer);
                save(inventory);
            }
        }, delay);
    }

    private void save(ExtraInventory inventory) {
        inventory.readMenu();
        store(inventory);
    }

    private void store(ExtraInventory inventory) {
        inventory.setChanged(false);
        inventory.saveStarted();
        repository.save(inventory.owner(), inventory.snapshot()).whenCompleteAsync((done, error) -> {
            inventory.saveFinished();
            if (error != null) {
                // Keep the items in memory. The next automatic save tries again.
                inventory.setChanged(true);
            } else {
                unloadIfIdle(inventory);
            }
        }, mainThread);
    }

    private void savePlayer(HumanEntity viewer) {
        if (config.current().inventory().savePlayerData() && viewer instanceof Player player
                && Bukkit.getPlayer(player.getUniqueId()) == player) {
            player.saveData();
        }
    }

    /**
     * Removes an inventory from memory after everybody who asked for it had a chance to open it. An admin may have
     * asked in the same moment. A menu that is not registered any more would neither be protected nor saved.
     */
    private void unloadLater(ExtraInventory inventory) {
        Bukkit.getScheduler().runTask(plugin, () -> unloadIfIdle(inventory));
    }

    private void unloadIfIdle(ExtraInventory inventory) {
        if (inventory.canBeUnloaded()) {
            loaded.remove(inventory.owner(), inventory);
        }
    }
}
