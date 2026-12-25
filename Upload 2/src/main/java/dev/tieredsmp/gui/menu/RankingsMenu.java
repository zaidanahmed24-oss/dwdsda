package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.command.CommandCatalog;
import dev.tieredsmp.config.settings.IconTemplate;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.gui.PagedMenu;
import dev.tieredsmp.gui.ProfileTags;
import dev.tieredsmp.player.PlayerProfile;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Everyone with a rank, best rank first. Admins can click a player to manage them. */
public final class RankingsMenu extends PagedMenu<PlayerProfile> {

    private final boolean specialOnly;
    private final boolean isAdmin;

    private RankingsMenu(PluginServices services, Player viewer, List<PlayerProfile> players, int page,
                         boolean specialOnly) {
        super(services, viewer, "rankings", players, page);
        this.specialOnly = specialOnly;
        this.isAdmin = CommandCatalog.Access.ADMIN.isGranted(viewer, services.settings().permissions());
    }

    /**
     * Creates the menu.
     *
     * @param services    the services of the plugin
     * @param viewer      who will see the menu
     * @param page        the page, starting at 0
     * @param specialOnly whether only ranks with bonuses are shown
     * @return the menu
     */
    public static @NotNull RankingsMenu create(@NotNull PluginServices services, @NotNull Player viewer, int page,
                                               boolean specialOnly) {
        // Players whose slot machine is still spinning are left out, or the result would be spoiled.
        List<PlayerProfile> players = services.ranks().ranking().stream()
                .filter(profile -> !profile.isRankHidden())
                .filter(profile -> !specialOnly || services.settings().ranks().isSpecial(profile.rank())).toList();
        return new RankingsMenu(services, viewer, players, page, specialOnly);
    }

    @Override
    protected void drawEntry(int slot, @NotNull PlayerProfile entry) {
        IconTemplate icon = template().icon("entry");
        if (isAdmin) {
            List<String> lore = new ArrayList<>(icon.lore());
            lore.add("");
            lore.add(template().icon("entry-admin-hint").name());
            icon = icon.withLore(lore);
        }
        Action manage = click -> open(new ManageMenu(services, viewer, entry.uniqueId(),
                () -> open(create(services, viewer, page(), specialOnly))));
        place(slot, services.items().createHead(icon, entry.uniqueId(), entry.name(),
                ProfileTags.of(services, entry)), isAdmin ? manage : null);
    }

    @Override
    protected void drawExtras() {
        if (!hasEntries()) {
            icon("empty", null);
        }
        icon(specialOnly ? "filter-special" : "filter-all",
                click -> open(create(services, viewer, 0, !specialOnly)));
    }

    @Override
    protected @NotNull Menu page(int newPage) {
        return create(services, viewer, newPage, specialOnly);
    }

    @Override
    protected void back() {
        open(isAdmin ? new MainMenu(services, viewer) : new HubMenu(services, viewer));
    }
}
