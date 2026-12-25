package dev.tieredsmp.command;

import java.util.List;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/** One of the commands behind {@code /tieredsmp}. */
@FunctionalInterface
public interface SubCommand {

    /**
     * Runs the command. The permission has already been checked.
     *
     * @param sender who typed the command
     * @param args   the arguments behind the name of the subcommand
     */
    void run(@NotNull CommandSender sender, @NotNull List<String> args);
}
