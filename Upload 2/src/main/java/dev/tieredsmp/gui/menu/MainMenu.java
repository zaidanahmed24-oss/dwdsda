package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.Tags;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** The admin menu that opens with {@code /tieredsmp}. */
public final class MainMenu extends Menu {

    /**
     * Creates the menu.
     *
     * @param services the services of the plugin
     * @param viewer   who will see the menu
     */
    public MainMenu(@NotNull PluginServices services, @NotNull Player viewer) {
        super(services, viewer, "main");
    }

    @Override
    protected void draw() {
        drawFrame();
        Component running = services.messages().get(services.season().isRunning() ? Message.LABEL_ENABLED
                : Message.LABEL_DISABLED);
        icon("start", click -> start(), Tags.text("season", services.season().number()),
                Tags.component("running", running));
        icon("randomize", click -> open(new ConfirmMenu(services, viewer, "question-randomize", () -> {
            viewer.closeInventory();
            services.season().randomize(viewer);
        }, () -> open(new MainMenu(services, viewer)))));
        icon("reroll", click -> open(new ConfirmMenu(services, viewer, "question-reroll", () -> {
            viewer.closeInventory();
            services.season().reroll(viewer, Bukkit.getOnlinePlayers());
        }, () -> open(new MainMenu(services, viewer)))));
        icon("players", click -> open(PlayerListMenu.create(services, viewer, 0)),
                Tags.text("online", Bukkit.getOnlinePlayers().size()));
        icon("rankings", click -> open(RankingsMenu.create(services, viewer, 0, false)),
                Tags.text("ranked", services.ranks().rankedCount()));
        icon("settings", click -> open(new SettingsMenu(services, viewer)));
        icon("config", click -> open(BonusTableMenu.create(services, viewer, 0)));
        icon("debug", click -> open(new DebugMenu(services, viewer)));
        icon("reload", click -> services.configAdmin().reload(viewer));
        icon("help", click -> open(new HelpMenu(services, viewer)));
        commonIcon("close", click -> viewer.closeInventory());
    }

    /** A running season is only wiped after a second click. */
    private void start() {
        if (!services.season().isRunning()) {
            viewer.closeInventory();
            services.season().start(viewer, false);
            return;
        }
        open(new ConfirmMenu(services, viewer, "question-start", () -> {
            viewer.closeInventory();
            services.season().start(viewer, true);
        }, () -> open(new MainMenu(services, viewer))));
    }
}
