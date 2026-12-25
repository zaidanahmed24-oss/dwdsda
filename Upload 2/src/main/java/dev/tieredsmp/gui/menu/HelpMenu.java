package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.command.CommandCatalog;
import dev.tieredsmp.config.settings.IconTemplate;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.message.Tags;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Explains the ranks and lists the commands the viewer may use. */
public final class HelpMenu extends Menu {

    /**
     * Creates the menu.
     *
     * @param services the services of the plugin
     * @param viewer   who will see the menu
     */
    public HelpMenu(@NotNull PluginServices services, @NotNull Player viewer) {
        super(services, viewer, "help");
    }

    @Override
    protected void draw() {
        drawFrame();
        TagResolver tags = TagResolver.resolver(Tags.text("max", services.settings().ranks().maxRank()),
                Tags.text("special", services.settings().ranks().specialRanks()));
        icon("ranks", null, tags);
        icon("stealing", null, tags);
        icon("bonuses", null, tags);

        IconTemplate template = template().icon("command");
        List<CommandCatalog.Entry> commands =
                CommandCatalog.visibleTo(viewer, services.settings().permissions());
        for (int i = 0; i < Math.min(commands.size(), template.slots().size()); i++) {
            CommandCatalog.Entry command = commands.get(i);
            place(template.slots().get(i), services.items().create(template, Tags.text("command", command.usage()),
                    Tags.text("description", command.description(services.settings()))), null);
        }
        boolean isAdmin = CommandCatalog.Access.ADMIN.isGranted(viewer, services.settings().permissions());
        commonIcon("back", click -> open(isAdmin ? new MainMenu(services, viewer) : new HubMenu(services, viewer)));
        commonIcon("close", click -> viewer.closeInventory());
    }
}
