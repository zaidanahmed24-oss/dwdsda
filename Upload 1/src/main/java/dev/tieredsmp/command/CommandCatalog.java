package dev.tieredsmp.command;

import dev.tieredsmp.config.settings.PermissionNodes;
import dev.tieredsmp.config.settings.PluginConfig;
import java.util.List;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;

/** The list of all commands, used by the help command, the help menu and error messages. */
public final class CommandCatalog {

    /** Who may use a command. */
    public enum Access {
        /** Players with the "use" permission. */
        USE,
        /** Players with the "admin" permission. */
        ADMIN,
        /** Players with the "extra inventory" permission. */
        EXTRA_INVENTORY;

        /**
         * Checks a permission.
         *
         * @param who         the player or the console
         * @param permissions the configured permission names
         * @return {@code true} if the command may be used
         */
        public boolean isGranted(@NotNull Permissible who, @NotNull PermissionNodes permissions) {
            return who.hasPermission(switch (this) {
                case USE -> permissions.use();
                case ADMIN -> permissions.admin();
                case EXTRA_INVENTORY -> permissions.extraInventory();
            });
        }
    }

    /**
     * A command.
     *
     * @param id        name of the command, also of its text in the {@code command-help} section
     * @param command   what the player types
     * @param arguments readable list of arguments, empty if there are none
     * @param access    who may use it
     */
    public record Entry(@NotNull String id, @NotNull String command, @NotNull String arguments,
                        @NotNull Access access) {

        /**
         * Returns the command with its arguments.
         *
         * @return for example {@code /tieredsmp setrank <player> <rank>}
         */
        public @NotNull String usage() {
            return arguments.isEmpty() ? command : command + " " + arguments;
        }

        /**
         * Returns the configured description.
         *
         * @param config the settings
         * @return the text
         */
        public @NotNull String description(@NotNull PluginConfig config) {
            return config.commandHelp().getOrDefault(id, "");
        }
    }

    /** All commands in the order they are shown. */
    public static final List<Entry> ENTRIES = List.of(
            new Entry("menu", "/tieredsmp", "", Access.USE),
            admin("start", ""),
            admin("reroll", "[player]"),
            admin("randomize", ""),
            admin("setrank", "<player> <rank>"),
            admin("removerank", "<player>"),
            admin("swap", "<player1> <player2>"),
            admin("givebonus", "<player> [rank|clear]"),
            admin("reset", ""),
            admin("reload", ""),
            admin("debug", "[toggle|slots] [rank]"),
            new Entry("info", "/tieredsmp info", "[player]", Access.USE),
            new Entry("list", "/tieredsmp list", "[page]", Access.USE),
            new Entry("einv", "/einv", "", Access.EXTRA_INVENTORY),
            new Entry("playtime", "/playtime", "[player]", Access.USE));

    private CommandCatalog() {
    }

    private static Entry admin(String id, String arguments) {
        return new Entry(id, "/tieredsmp " + id, arguments, Access.ADMIN);
    }

    /**
     * Lists the commands somebody may use.
     *
     * @param who         the player or the console
     * @param permissions the configured permission names
     * @return the commands
     */
    public static @NotNull List<Entry> visibleTo(@NotNull Permissible who, @NotNull PermissionNodes permissions) {
        return ENTRIES.stream().filter(entry -> entry.access().isGranted(who, permissions)).toList();
    }
}
