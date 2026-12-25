package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.gui.PlayerFace;
import dev.tieredsmp.gui.ProfileTags;
import dev.tieredsmp.player.PlayerProfile;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** The menu that opens with {@code /tieredsmp} for players without admin rights. */
public final class HubMenu extends Menu {

    /**
     * Creates the menu.
     *
     * @param services the services of the plugin
     * @param viewer   who will see the menu
     */
    public HubMenu(@NotNull PluginServices services, @NotNull Player viewer) {
        super(services, viewer, "hub");
    }

    @Override
    protected boolean isLive() {
        return true;
    }

    @Override
    protected void draw() {
        drawFrame();
        Optional<PlayerProfile> profile = services.profiles().of(viewer);
        profile.ifPresent(own -> head("profile", null, PlayerFace.of(own), ProfileTags.of(services, own)));
        icon("rankings", click -> open(RankingsMenu.create(services, viewer, 0, false)));
        icon("extra-inventory", click -> {
            viewer.closeInventory();
            services.inventories().openOwn(viewer);
        }, services.formatter().tags(services.bonuses().of(viewer)));
        icon("preferences", click -> open(new PreferencesMenu(services, viewer)));
        icon("close", click -> viewer.closeInventory());
    }
}
