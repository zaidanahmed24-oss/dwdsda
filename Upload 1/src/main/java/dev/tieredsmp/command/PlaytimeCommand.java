package dev.tieredsmp.command;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.command.CommandCatalog.Access;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.Tags;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /playtime} shows the playtime of the sender or of another player. */
public final class PlaytimeCommand implements TabExecutor {

    private final PluginServices services;
    private final CommandSupport support;

    /**
     * Creates the command.
     *
     * @param services the services of the plugin
     */
    public PlaytimeCommand(@NotNull PluginServices services) {
        this.services = services;
        this.support = new CommandSupport(services);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             @NotNull String @NotNull [] args) {
        if (!Access.USE.isGranted(sender, services.settings().permissions())) {
            services.messages().send(sender, Message.NO_PERMISSION);
        } else if (args.length > 0) {
            support.withPlayer(sender, args[0], profile -> services.messages().send(sender, Message.PLAYTIME_OTHER,
                    services.playtime().parts(services.playtime().total(profile)),
                    Tags.text("player", profile.name())));
        } else if (sender instanceof Player player) {
            services.profiles().of(player).ifPresentOrElse(profile -> services.messages().send(player,
                            Message.PLAYTIME_OWN, services.playtime().parts(services.playtime().total(profile))),
                    () -> services.messages().send(player, Message.DATA_LOADING));
        } else {
            support.sendUsage(sender, "playtime");
        }
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        return args.length == 1 && Access.USE.isGranted(sender, services.settings().permissions())
                ? support.suggestPlayers(args[0]) : List.of();
    }
}
