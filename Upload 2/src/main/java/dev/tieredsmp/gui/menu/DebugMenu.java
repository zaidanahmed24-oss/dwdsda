package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.Tags;
import java.util.random.RandomGenerator;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

/** Live status of the plugin and tools for testing. */
public final class DebugMenu extends Menu {

    /**
     * Creates the menu.
     *
     * @param services the services of the plugin
     * @param viewer   who will see the menu
     */
    public DebugMenu(@NotNull PluginServices services, @NotNull Player viewer) {
        super(services, viewer, "debug");
    }

    @Override
    protected boolean isLive() {
        return true;
    }

    @Override
    protected void draw() {
        drawFrame();
        TagResolver tags = services.diagnostics().tags();
        for (String id : new String[] {"plugin", "database", "memory", "cache"}) {
            icon(id, null, tags);
        }
        boolean debug = services.log().isDebug();
        icon("logging", click -> services.configAdmin().set(viewer, "general.debug", !debug),
                Tags.component("state", services.messages().get(debug ? Message.LABEL_ENABLED
                        : Message.LABEL_DISABLED)));
        icon("preview", this::preview);
        icon("save", click -> {
            services.profiles().saveChanged();
            services.inventories().saveChanged();
        });
        icon("back", click -> open(new MainMenu(services, viewer)));
    }

    private void preview(ClickType click) {
        int special = services.settings().ranks().specialRanks();
        int max = services.settings().ranks().maxRank();
        RandomGenerator random = RandomGenerator.getDefault();
        int rank = click.isShiftClick() ? 1
                : click.isRightClick() ? random.nextInt(special + 1, max + 1) : random.nextInt(1, special + 1);
        viewer.closeInventory();
        services.messages().send(viewer, Message.DEBUG_PREVIEW, Tags.text("number", rank));
        services.animations().preview(viewer, rank, Math.max(1, services.season().number()));
    }
}
