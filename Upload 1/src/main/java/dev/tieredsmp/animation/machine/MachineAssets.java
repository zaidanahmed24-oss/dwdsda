package dev.tieredsmp.animation.machine;

import dev.tieredsmp.config.settings.AnimationSettings.DigitLook;
import dev.tieredsmp.config.settings.IconTemplate;
import dev.tieredsmp.config.settings.MenuTemplate;
import dev.tieredsmp.config.settings.PluginConfig;
import dev.tieredsmp.gui.ItemFactory;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.rank.RankTier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Items and texts that all slot machines share.
 *
 * <p>With 300 machines running at the same time, creating items and formatting gradients for every frame would be far
 * too slow. Everything that looks the same for all players is created once and then only passed around. A screen can
 * also tell by the identity of an item whether a slot has to be sent to the player again.
 */
public final class MachineAssets {

    /** Number of steps until the colours of the intro title have moved once through the text. */
    private static final int TITLE_FRAMES = 20;

    private final PluginConfig config;
    private final MenuTemplate template;
    private final ItemFactory items;
    private final MessageService messages;
    private final Map<DigitLook, ItemStack[]> digits = new HashMap<>();
    private final Map<DyeColor, ItemStack> lights = new HashMap<>();
    private final Map<Material, ItemStack> coins = new HashMap<>();
    private final Map<String, ItemStack> parts = new HashMap<>();
    private final Component[] introTitles = new Component[TITLE_FRAMES];
    private final Map<Integer, Component> countdown = new HashMap<>();

    /**
     * Prepares the assets.
     *
     * @param config   the settings
     * @param items    creates items
     * @param messages formats texts
     */
    public MachineAssets(@NotNull PluginConfig config, @NotNull ItemFactory items, @NotNull MessageService messages) {
        this.config = config;
        this.template = config.gui().menu("machine");
        this.items = items;
        this.messages = messages;
    }

    /**
     * Returns the settings the assets were made from. A running machine keeps using them after a reload.
     *
     * @return the settings
     */
    public @NotNull PluginConfig config() {
        return config;
    }

    /**
     * Returns the menu section of the slot machine.
     *
     * @return titles and items
     */
    public @NotNull MenuTemplate template() {
        return template;
    }

    /**
     * Returns the banner of a digit.
     *
     * @param look  the colours
     * @param digit the digit from 0 to 9
     * @return the shared item
     */
    @NotNull ItemStack digit(@NotNull DigitLook look, int digit) {
        ItemStack[] row = digits.computeIfAbsent(look, colors -> new ItemStack[10]);
        if (row[digit] == null) {
            row[digit] = DigitBanner.create(digit, look.digit(), look.background());
        }
        return row[digit];
    }

    /**
     * Returns a marquee light.
     *
     * @param color the colour
     * @return the shared item
     */
    @NotNull ItemStack light(@NotNull DyeColor color) {
        return lights.computeIfAbsent(color,
                dye -> ItemFactory.blank(Material.valueOf(dye.name() + "_STAINED_GLASS_PANE")));
    }

    /**
     * Returns an item that rains down the machine.
     *
     * @param material the item type
     * @return the shared item
     */
    @NotNull ItemStack coin(@NotNull Material material) {
        return coins.computeIfAbsent(material, ItemFactory::blank);
    }

    /**
     * Returns a part of the machine that looks the same for every player.
     *
     * @param id name of the item in the config
     * @return the shared item
     */
    @NotNull ItemStack part(@NotNull String id) {
        return parts.computeIfAbsent(id, name -> items.create(template.icon(name)));
    }

    /**
     * Returns the list of prizes.
     *
     * @return the shared item
     */
    @NotNull ItemStack paytable() {
        return parts.computeIfAbsent("paytable", name -> {
            String line = template.icon("paytable-line").name();
            String singleLine = template.icon("paytable-line-single").name();
            List<Component> lines = new ArrayList<>();
            for (RankTier tier : config.ranks().tiers()) {
                int to = Math.min(tier.to(), config.ranks().maxRank());
                lines.add(messages.formatItemText(tier.from() == to ? singleLine : line, Tags.component("tier", messages.format(tier.name())),
                        Tags.text("from", tier.from()), Tags.text("to", to)));
            }
            IconTemplate icon = template.icon(name);
            return items.create(icon, Map.of("<tiers>", lines));
        });
    }

    /**
     * Returns the intro title with moving colours.
     *
     * @param step number of the frame, counting up
     * @return the shared text
     */
    @NotNull Component introTitle(int step) {
        int frame = Math.floorMod(step, TITLE_FRAMES);
        if (introTitles[frame] == null) {
            // MiniMessage accepts phases from -1 to 1.
            double phase = 1.0 - 2.0 * frame / TITLE_FRAMES;
            introTitles[frame] = messages.get(Message.MACHINE_INTRO_TITLE, Tags.raw("phase", phase));
        }
        return introTitles[frame];
    }

    /**
     * Returns the big number of the countdown.
     *
     * @param number the number
     * @return the shared text
     */
    @NotNull Component countdown(int number) {
        return countdown.computeIfAbsent(number,
                count -> messages.get(Message.MACHINE_COUNTDOWN_TITLE, Tags.text("count", count)));
    }
}
