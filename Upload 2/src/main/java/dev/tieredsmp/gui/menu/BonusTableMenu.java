package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.config.settings.IconTemplate;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.gui.PagedMenu;
import dev.tieredsmp.rank.RankTier;
import java.util.List;
import java.util.stream.IntStream;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/** Shows the bonuses of every special rank. A click opens the editor for a rank. */
public final class BonusTableMenu extends PagedMenu<Integer> {

    /** Items cannot be shown with a higher number than this. */
    private static final int LARGEST_STACK = 64;

    private BonusTableMenu(PluginServices services, Player viewer, List<Integer> ranks, int page) {
        super(services, viewer, "config", ranks, page);
    }

    /**
     * Creates the menu.
     *
     * @param services the services of the plugin
     * @param viewer   who will see the menu
     * @param page     the page, starting at 0
     * @return the menu
     */
    public static @NotNull BonusTableMenu create(@NotNull PluginServices services, @NotNull Player viewer, int page) {
        return new BonusTableMenu(services, viewer,
                IntStream.rangeClosed(1, services.settings().ranks().specialRanks()).boxed().toList(), page);
    }

    @Override
    protected void drawEntry(int slot, @NotNull Integer rank) {
        RankTier tier = services.formatter().tier(rank);
        Material material = tier == null ? Material.PAPER
                : Material.valueOf(tier.win().background().name() + "_CONCRETE");
        IconTemplate icon = template().icon("entry").withMaterial(material);
        ItemStack item = services.items().create(icon, services.formatter().tags(rank),
                services.formatter().tags(services.settings().bonusTable().of(rank)));
        // The number on the item is the rank.
        item.setAmount(rank <= LARGEST_STACK ? rank : 1);
        place(slot, item, click -> open(new BonusEditMenu(services, viewer, rank, page())));
    }

    @Override
    protected @NotNull Menu page(int newPage) {
        return create(services, viewer, newPage);
    }

    @Override
    protected void back() {
        open(new MainMenu(services, viewer));
    }
}
