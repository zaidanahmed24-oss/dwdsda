package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.gui.PagedMenu;
import dev.tieredsmp.gui.ProfileTags;
import dev.tieredsmp.player.PlayerProfile;
import java.util.Comparator;
import java.util.List;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** All online players. A click opens the management menu of a player. */
public final class PlayerListMenu extends PagedMenu<PlayerProfile> {

    private PlayerListMenu(PluginServices services, Player viewer, List<PlayerProfile> players, int page) {
        super(services, viewer, "players", players, page);
    }

    /**
     * Creates the menu.
     *
     * @param services the services of the plugin
     * @param viewer   who will see the menu
     * @param page     the page, starting at 0
     * @return the menu
     */
    public static @NotNull PlayerListMenu create(@NotNull PluginServices services, @NotNull Player viewer, int page) {
        List<PlayerProfile> players = services.profiles().loaded().stream().filter(PlayerProfile::isOnline)
                .sorted(Comparator.comparing(PlayerProfile::name, String.CASE_INSENSITIVE_ORDER)).toList();
        return new PlayerListMenu(services, viewer, players, page);
    }

    @Override
    protected void drawEntry(int slot, @NotNull PlayerProfile entry) {
        place(slot, services.items().createHead(template().icon("entry"), entry.uniqueId(), entry.name(),
                ProfileTags.of(services, entry)), click -> open(new ManageMenu(services, viewer, entry.uniqueId(),
                () -> open(create(services, viewer, page())))));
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
