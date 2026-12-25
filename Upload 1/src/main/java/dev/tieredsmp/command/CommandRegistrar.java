package dev.tieredsmp.command;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.config.settings.PermissionNodes;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Connects the commands of {@code plugin.yml} with their classes and with the configured permissions. */
public final class CommandRegistrar {

    private final JavaPlugin plugin;
    private final PluginServices services;
    private @Nullable PermissionNodes active;

    /**
     * Creates the registrar.
     *
     * @param plugin   owner of the commands
     * @param services the services of the plugin
     */
    public CommandRegistrar(@NotNull JavaPlugin plugin, @NotNull PluginServices services) {
        this.plugin = plugin;
        this.services = services;
    }

    /** Activates all commands. Their permissions follow every config change. */
    public void registerAll() {
        bind("tieredsmp", new TieredSmpCommand(services));
        bind("einv", new ExtraInventoryCommand(services));
        bind("playtime", new PlaytimeCommand(services));
        services.config().onChange(config -> applyPermissions(config.permissions()));
    }

    private void bind(String name, TabExecutor executor) {
        PluginCommand command = command(name);
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    private void applyPermissions(PermissionNodes nodes) {
        if (nodes.equals(active)) {
            return;
        }
        active = nodes;
        // Renamed permissions are not listed in plugin.yml, so they get the same default as the original ones here.
        declare(nodes.use(), PermissionDefault.TRUE, Map.of());
        declare(nodes.extraInventory(), PermissionDefault.TRUE, Map.of());
        declare(nodes.bypass(), PermissionDefault.FALSE, Map.of());
        declare(nodes.admin(), PermissionDefault.OP, Map.of(nodes.use(), true, nodes.extraInventory(), true));

        command("tieredsmp").setPermission(nodes.use());
        command("einv").setPermission(nodes.extraInventory());
        command("playtime").setPermission(nodes.use());
        // Players only see commands they may use. The list they got when they joined may be outdated now.
        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
    }

    private static void declare(String node, PermissionDefault defaultValue, Map<String, Boolean> children) {
        PluginManager manager = Bukkit.getPluginManager();
        if (manager.getPermission(node) == null) {
            manager.addPermission(new Permission(node, "TieredSMP", defaultValue, children));
        }
    }

    private PluginCommand command(String name) {
        PluginCommand command = plugin.getCommand(name);
        if (command == null) {
            throw new IllegalStateException("The command " + name + " is missing in plugin.yml");
        }
        return command;
    }
}
