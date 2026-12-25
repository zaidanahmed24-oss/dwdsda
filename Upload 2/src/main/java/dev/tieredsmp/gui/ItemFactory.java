package dev.tieredsmp.gui;

import dev.tieredsmp.config.settings.IconTemplate;
import dev.tieredsmp.message.MessageService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Creates the items shown in menus from the templates of the config. */
public final class ItemFactory {

    private final MessageService messages;

    /**
     * Creates the factory.
     *
     * @param messages formats names and lore
     */
    public ItemFactory(@NotNull MessageService messages) {
        this.messages = messages;
    }

    /**
     * Creates an item.
     *
     * @param template the look of the item
     * @param tags     values for the placeholders in name and lore
     * @return the item
     */
    public @NotNull ItemStack create(@NotNull IconTemplate template, @NotNull TagResolver... tags) {
        return create(template, Map.of(), tags);
    }

    /**
     * Creates an item whose lore contains lists of unknown length.
     *
     * @param template the look of the item
     * @param blocks   lines by placeholder. A lore line that consists only of such a placeholder is replaced by all of
     *                 its lines.
     * @param tags     values for the other placeholders in name and lore
     * @return the item
     */
    public @NotNull ItemStack create(@NotNull IconTemplate template, @NotNull Map<String, List<Component>> blocks,
                                     @NotNull TagResolver... tags) {
        ItemStack item = new ItemStack(template.material());
        item.editMeta(meta -> {
            if (template.name().isEmpty() && template.lore().isEmpty()) {
                meta.setHideTooltip(true);
                return;
            }
            meta.customName(messages.formatItemText(template.name(), tags));
            List<Component> lore = new ArrayList<>();
            for (String line : template.lore()) {
                List<Component> block = blocks.get(line.trim());
                if (block == null) {
                    lore.add(messages.formatItemText(line, tags));
                } else {
                    lore.addAll(block);
                }
            }
            meta.lore(lore);
            // Swords and helmets would list their damage and armour below our text.
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            if (template.glow()) {
                meta.setEnchantmentGlintOverride(true);
            }
        });
        return item;
    }

    /**
     * Creates an item and, if it is a player head, shows the face of a player on it.
     *
     * @param template the look of the item
     * @param owner    the player whose face is shown
     * @param name     the player's name
     * @param tags     values for the placeholders in name and lore
     * @return the item
     */
    public @NotNull ItemStack createHead(@NotNull IconTemplate template, @NotNull UUID owner, @NotNull String name,
                                         @NotNull TagResolver... tags) {
        ItemStack item = create(template, tags);
        item.editMeta(SkullMeta.class, meta -> {
            Player online = Bukkit.getPlayer(owner);
            // The skin of online players is known. For everyone else the game client looks it up by itself.
            meta.setPlayerProfile(online != null ? online.getPlayerProfile() : Bukkit.createProfile(owner, name));
        });
        return item;
    }

    /**
     * Returns the name of an item the way players see it.
     *
     * @param item the item
     * @return the custom name, or the translated name of the item type
     */
    public static @NotNull Component nameOf(@NotNull ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        Component custom = meta == null ? null : meta.customName();
        return custom != null ? custom : Component.translatable(item.translationKey());
    }

    /**
     * Creates a decoration without a tooltip.
     *
     * @param material the item type
     * @return the item, or {@code null} for air
     */
    public static @Nullable ItemStack blank(@NotNull Material material) {
        if (material.isAir()) {
            return null;
        }
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> meta.setHideTooltip(true));
        return item;
    }
}
