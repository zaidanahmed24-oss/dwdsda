package dev.tieredsmp.command;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.command.CommandCatalog.Access;
import dev.tieredsmp.config.settings.PermissionNodes;
import dev.tieredsmp.message.Message;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /einv} opens the extra inventory. Admins can add a name to open the one of another player. */
public final class ExtraInventoryCommand implements TabExecutor {

    private final PluginServices services;
    private final CommandSupport support;

    /**
     * Creates the command.
     *
     * @param services the services of the plugin
     */
    public ExtraInventoryCommand(@NotNull PluginServices services) {
        this.services = services;
        this.support = new CommandSupport(services);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             @NotNull String @NotNull [] args) {
        PermissionNodes permissions = services.settings().permissions();
        if (!(sender instanceof Player player)) {
            services.messages().send(sender, Message.PLAYERS_ONLY);
        } else if (args.length > 0 && Access.ADMIN.isGranted(player, permissions)) {
            support.withPlayer(player, args[0], profile -> services.inventories().openFor(player, profile));
        } else if (Access.EXTRA_INVENTORY.isGranted(player, permissions)) {
            services.inventories().openOwn(player);
        } else {
            services.messages().send(player, Message.NO_PERMISSION);
        }
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        return args.length == 1 && Access.ADMIN.isGranted(sender, services.settings().permissions())
                ? support.suggestPlayers(args[0]) : List.of();
    }
}
