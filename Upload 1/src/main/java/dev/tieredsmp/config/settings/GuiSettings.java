package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

/**
 * The {@code gui} section.
 *
 * @param border items around the menus, used in turn
 * @param filler item in unused slots, {@link Material#AIR} for none
 * @param menus  all menus by name
 */
public record GuiSettings(@NotNull List<Material> border, @NotNull Material filler,
                          @NotNull Map<String, MenuTemplate> menus) {

    static GuiSettings read(SectionReader in) {
        Map<String, MenuTemplate> menus = new HashMap<>();
        for (String id : in.allKeys()) {
            if (!id.equals("border") && !id.equals("filler")) {
                menus.put(id, MenuTemplate.read(in.section(id)));
            }
        }
        List<Material> border = in.materials("border");
        // AIR is a valid choice here although it is not an item.
        Material filler = in.text("filler").equalsIgnoreCase("AIR") ? Material.AIR : in.material("filler");
        return new GuiSettings(border.isEmpty() ? List.of(Material.BLACK_STAINED_GLASS_PANE) : border, filler,
                Map.copyOf(menus));
    }

    /**
     * Returns a menu.
     *
     * @param id name of the menu in the config
     * @return the menu
     * @throws IllegalArgumentException if the bundled config has no such menu, which is a programming error
     */
    public @NotNull MenuTemplate menu(@NotNull String id) {
        MenuTemplate menu = menus.get(id);
        if (menu == null) {
            throw new IllegalArgumentException("config.yml has no menu called " + id);
        }
        return menu;
    }
}
