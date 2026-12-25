package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;
import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.NotNull;

/**
 * A menu as it is written in the config.
 *
 * @param title  the title in MiniMessage format
 * @param rows   number of rows, 1 to 6
 * @param texts  additional titles of the menu by name
 * @param icons  the items by name
 */
public record MenuTemplate(@NotNull String title, int rows, @NotNull Map<String, String> texts,
                           @NotNull Map<String, IconTemplate> icons) {

    static MenuTemplate read(SectionReader in) {
        Map<String, IconTemplate> icons = new HashMap<>();
        SectionReader items = in.section("items");
        for (String id : items.allKeys()) {
            icons.put(id, IconTemplate.read(items.section(id)));
        }
        Map<String, String> texts = new HashMap<>();
        SectionReader titles = in.section("titles");
        for (String id : titles.allKeys()) {
            texts.put(id, titles.text(id));
        }
        if (in.has("title-other")) {
            texts.put("other", in.text("title-other"));
        }
        return new MenuTemplate(in.text("title"), in.integer("rows", 1, 6), Map.copyOf(texts), Map.copyOf(icons));
    }

    /**
     * Returns an item of the menu.
     *
     * @param id name of the item in the config
     * @return the item
     * @throws IllegalArgumentException if the bundled config has no such item, which is a programming error
     */
    public @NotNull IconTemplate icon(@NotNull String id) {
        IconTemplate icon = icons.get(id);
        if (icon == null) {
            throw new IllegalArgumentException("config.yml has no menu item called " + id);
        }
        return icon;
    }

    /**
     * Returns an additional title.
     *
     * @param id name of the title in the config
     * @return the title in MiniMessage format
     */
    public @NotNull String text(@NotNull String id) {
        return texts.getOrDefault(id, title);
    }

    /**
     * Returns the number of slots.
     *
     * @return rows times nine
     */
    public int size() {
        return rows * 9;
    }
}
