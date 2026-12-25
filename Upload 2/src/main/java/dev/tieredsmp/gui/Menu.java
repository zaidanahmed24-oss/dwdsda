package dev.tieredsmp.gui;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.config.settings.IconTemplate;
import dev.tieredsmp.config.settings.MenuTemplate;
import dev.tieredsmp.effect.SoundCue;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Base class of all menus.
 *
 * <p>A menu describes its content in {@link #draw()}. Every item can have an action. Items can never be taken out,
 * because the {@link GuiManager} cancels every click before it calls the action.
 */
public abstract class Menu implements InventoryHolder {

    /** What happens when an item is clicked. */
    @FunctionalInterface
    public interface Action {

        /**
         * Runs one tick after the click, because Minecraft does not allow opening menus during the click itself.
         *
         * @param click which mouse button or key was used
         */
        void run(@NotNull ClickType click);
    }

    private static final int COLUMNS = 9;

    protected final PluginServices services;
    protected final Player viewer;
    private final String templateId;
    private final Inventory inventory;
    private final Map<Integer, Action> actions = new HashMap<>();

    /**
     * Creates the menu. It is filled when it is opened.
     *
     * @param services   the services of the plugin
     * @param viewer     who will see the menu
     * @param templateId name of the menu in the config
     * @param titleTags  values for the placeholders in the title
     */
    protected Menu(@NotNull PluginServices services, @NotNull Player viewer, @NotNull String templateId,
                   @NotNull TagResolver... titleTags) {
        this.services = services;
        this.viewer = viewer;
        this.templateId = templateId;
        this.inventory = Bukkit.createInventory(this, template().size(),
                services.messages().format(template().title(), titleTags));
    }

    @Override
    public final @NotNull Inventory getInventory() {
        return inventory;
    }

    /** Places all items. Called when the menu opens and whenever it has to show new data. */
    protected abstract void draw();

    /**
     * Checks whether the menu shows values that change all the time.
     *
     * @return {@code true} to draw the menu again every second
     */
    protected boolean isLive() {
        return false;
    }

    /** Draws the whole menu again. */
    protected final void redraw() {
        actions.clear();
        inventory.clear();
        draw();
    }

    /**
     * Opens another menu for the same viewer.
     *
     * @param next the menu
     */
    protected final void open(@NotNull Menu next) {
        services.gui().open(next);
    }

    /**
     * Returns the config section of the menu.
     *
     * @return the current template, also after a reload
     */
    protected final @NotNull MenuTemplate template() {
        return services.settings().gui().menu(templateId);
    }

    /**
     * Places an item at the slot configured for it.
     *
     * @param id     name of the item in the config
     * @param action what a click does, {@code null} for nothing
     * @param tags   values for the placeholders in name and lore
     */
    protected final void icon(@NotNull String id, @Nullable Action action, @NotNull TagResolver... tags) {
        icon(template().icon(id), action, tags);
    }

    /**
     * Places an item used in several menus, such as the close button.
     *
     * @param id     name of the item in the {@code common} section
     * @param action what a click does
     * @param tags   values for the placeholders in name and lore
     */
    protected final void commonIcon(@NotNull String id, @NotNull Action action, @NotNull TagResolver... tags) {
        icon(services.settings().gui().menu("common").icon(id), action, tags);
    }

    private void icon(IconTemplate icon, @Nullable Action action, TagResolver... tags) {
        ItemStack item = services.items().create(icon, tags);
        icon.slots().forEach(slot -> place(slot, item, action));
    }

    /**
     * Places a player head at the slot configured for it. Other item types are placed as they are.
     *
     * @param id     name of the item in the config
     * @param action what a click does, {@code null} for nothing
     * @param owner  the player whose face is shown
     * @param tags   values for the placeholders in name and lore
     */
    protected final void head(@NotNull String id, @Nullable Action action, @NotNull PlayerFace owner,
                              @NotNull TagResolver... tags) {
        IconTemplate icon = template().icon(id);
        place(icon.slot(), services.items().createHead(icon, owner.id(), owner.name(), tags), action);
    }

    /**
     * Places any item.
     *
     * @param slot   the slot. Slots outside of the menu are ignored, they can only come from a changed config.
     * @param item   the item
     * @param action what a click does, {@code null} for nothing
     */
    protected final void place(int slot, @NotNull ItemStack item, @Nullable Action action) {
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, item);
        if (action == null) {
            actions.remove(slot);
        } else {
            actions.put(slot, action);
        }
    }

    /** Draws the coloured frame and fills the inside with the filler item. Call it before placing any icons. */
    protected final void drawFrame() {
        List<Material> border = services.settings().gui().border();
        ItemStack filler = ItemFactory.blank(services.settings().gui().filler());
        int rows = inventory.getSize() / COLUMNS;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            int row = slot / COLUMNS;
            int column = slot % COLUMNS;
            boolean isEdge = row == 0 || row == rows - 1 || column == 0 || column == COLUMNS - 1;
            inventory.setItem(slot, isEdge ? ItemFactory.blank(border.get((row + column) % border.size())) : filler);
        }
    }

    /** Plays the sound for something that is not possible. */
    protected final void denied() {
        services.effects().play(viewer, SoundCue.MENU_ERROR);
    }

    /**
     * Runs the action of an item.
     *
     * @param slot  the clicked slot
     * @param click which mouse button or key was used
     */
    final void click(int slot, @NotNull ClickType click) {
        Action action = actions.get(slot);
        if (action != null) {
            action.run(click);
        }
    }

    /**
     * Checks whether a slot does anything.
     *
     * @param slot the slot
     * @return {@code true} if the item has an action
     */
    final boolean hasAction(int slot) {
        return actions.containsKey(slot);
    }
}
