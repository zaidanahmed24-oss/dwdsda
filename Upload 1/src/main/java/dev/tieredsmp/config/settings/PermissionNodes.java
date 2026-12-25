package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;
import org.jetbrains.annotations.NotNull;

/**
 * The {@code permissions} section.
 *
 * @param admin          admin commands and menus
 * @param use            player menu, rankings, info and playtime
 * @param extraInventory the {@code /einv} command
 * @param bypass         players with this permission are left out of rank swaps
 */
public record PermissionNodes(@NotNull String admin, @NotNull String use, @NotNull String extraInventory,
                              @NotNull String bypass) {

    static PermissionNodes read(SectionReader in) {
        return new PermissionNodes(node(in, "admin", "tieredsmp.admin"), node(in, "use", "tieredsmp.use"),
                node(in, "extra-inventory", "tieredsmp.einv"), node(in, "bypass", "tieredsmp.bypass"));
    }

    private static String node(SectionReader in, String key, String fallback) {
        String node = in.text(key).trim();
        if (node.matches("[A-Za-z0-9_.-]+")) {
            return node;
        }
        in.report(key, node, "a permission such as " + fallback);
        return fallback;
    }
}
