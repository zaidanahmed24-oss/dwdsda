package dev.tieredsmp.config;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Reads typed values from a config section and falls back to the bundled {@code config.yml}.
 *
 * <p>A typo in the config must never stop the server. Every value that is missing or invalid is replaced with the
 * bundled default, and invalid values are collected so they can be shown to the admin with their exact path.
 */
public final class SectionReader {

    private static final String TEXT = "text with tags such as <red> instead of the old colour codes";

    private final @Nullable ConfigurationSection user;
    private final @Nullable ConfigurationSection bundled;
    private final String path;
    private final List<String> problems;

    /**
     * Creates a reader for a whole file.
     *
     * @param user     the file edited by the admin
     * @param bundled  the default file inside the jar
     * @param problems receives one readable line for every invalid value
     */
    public SectionReader(@NotNull ConfigurationSection user, @NotNull ConfigurationSection bundled,
                         @NotNull List<String> problems) {
        this(user, bundled, "", problems);
    }

    private SectionReader(@Nullable ConfigurationSection user, @Nullable ConfigurationSection bundled, String path,
                          List<String> problems) {
        this.user = user;
        this.bundled = bundled;
        this.path = path;
        this.problems = problems;
    }

    /**
     * Opens a nested section.
     *
     * @param key the name of the section
     * @return a reader for it, also when the section does not exist
     */
    public @NotNull SectionReader section(@NotNull String key) {
        return section(key, key);
    }

    /**
     * Opens a nested section that was created by the admin and may not exist in the bundled file.
     *
     * @param key      the name of the section
     * @param template the bundled section to take missing values from when there is none with the same name
     * @return a reader for the section
     */
    public @NotNull SectionReader section(@NotNull String key, @NotNull String template) {
        ConfigurationSection defaults = sectionOf(bundled, key);
        return new SectionReader(sectionOf(user, key), defaults != null ? defaults : sectionOf(bundled, template),
                pathOf(key), problems);
    }

    /**
     * Lists the entries of a section whose content belongs to the admin. Bundled entries are only used when the whole
     * section is missing.
     *
     * @return the keys in file order
     */
    public @NotNull Set<String> ownKeys() {
        ConfigurationSection source = user != null ? user : bundled;
        return source == null ? Set.of() : new LinkedHashSet<>(source.getKeys(false));
    }

    /**
     * Lists the entries of both files, bundled entries first.
     *
     * @return the keys of this section
     */
    public @NotNull Set<String> allKeys() {
        Set<String> keys = new LinkedHashSet<>();
        if (bundled != null) {
            keys.addAll(bundled.getKeys(false));
        }
        if (user != null) {
            keys.addAll(user.getKeys(false));
        }
        return keys;
    }

    /**
     * Checks whether a value exists in either file.
     *
     * @param key the name of the value
     * @return {@code true} if a value can be read
     */
    public boolean has(@NotNull String key) {
        return raw(user, key) != null || raw(bundled, key) != null;
    }

    /**
     * Reads a text.
     *
     * @param key the name of the value
     * @return the text, or an empty text if the value does not exist
     */
    public @NotNull String text(@NotNull String key) {
        return read(key, TEXT, "", value ->
                value instanceof String || value instanceof Number || value instanceof Boolean
                        ? Optional.of(value.toString()).filter(SectionReader::isReadable) : Optional.empty());
    }

    /**
     * Reads a text that may be written as one line or as a list of lines.
     *
     * @param key the name of the value
     * @return the lines, empty if the value does not exist
     */
    public @NotNull List<String> lines(@NotNull String key) {
        return read(key, "one line or a list of lines, each a " + TEXT, List.of(), value -> {
            if (value instanceof ConfigurationSection) {
                return Optional.empty();
            }
            List<String> lines = value instanceof List<?> list
                    ? list.stream().map(line -> line == null ? "" : line.toString()).toList()
                    : List.of(value.toString());
            return Optional.of(lines).filter(all -> all.stream().allMatch(SectionReader::isReadable));
        });
    }

    /** MiniMessage refuses to read texts with the old colour codes, so they must never get past the config. */
    private static boolean isReadable(String text) {
        return text.indexOf(LegacyComponentSerializer.SECTION_CHAR) < 0;
    }

    /**
     * Reads a whole number.
     *
     * @param key the name of the value
     * @param min the smallest allowed number
     * @param max the largest allowed number
     * @return the number
     */
    public int integer(@NotNull String key, int min, int max) {
        return read(key, "whole number from " + min + " to " + max, min, value -> number(value)
                .filter(number -> number == Math.rint(number) && number >= min && number <= max)
                .map(Double::intValue));
    }

    /**
     * Reads a number.
     *
     * @param key the name of the value
     * @param min the smallest allowed number
     * @param max the largest allowed number
     * @return the number
     */
    public double decimal(@NotNull String key, double min, double max) {
        return read(key, "number from " + min + " to " + max, min, value -> number(value)
                .filter(number -> number >= min && number <= max));
    }

    /**
     * Reads a switch.
     *
     * @param key the name of the value
     * @return {@code true} or {@code false}
     */
    public boolean flag(@NotNull String key) {
        return read(key, "true or false", false, value -> switch (value.toString().toLowerCase(Locale.ROOT)) {
            case "true" -> Optional.of(true);
            case "false" -> Optional.of(false);
            default -> Optional.empty();
        });
    }

    /**
     * Reads one of the constants of an enum. Upper and lower case do not matter.
     *
     * @param key  the name of the value
     * @param type the enum
     * @param <E>  the enum
     * @return the constant
     */
    public <E extends Enum<E>> @NotNull E constant(@NotNull String key, @NotNull Class<E> type) {
        E[] constants = type.getEnumConstants();
        return read(key, describe(type), constants[0], value -> parseConstant(value, type));
    }

    /**
     * Reads a list of enum constants. Entries that do not exist are skipped.
     *
     * @param key  the name of the value
     * @param type the enum
     * @param <E>  the enum
     * @return the constants in file order
     */
    public <E extends Enum<E>> @NotNull List<E> constants(@NotNull String key, @NotNull Class<E> type) {
        List<E> result = new ArrayList<>();
        for (String entry : lines(key)) {
            parseConstant(entry, type).ifPresentOrElse(result::add, () -> report(key, entry, describe(type)));
        }
        return List.copyOf(result);
    }

    /**
     * Reads an item type.
     *
     * @param key the name of the value
     * @return the item, or {@link Material#STONE} if the value does not exist
     */
    public @NotNull Material material(@NotNull String key) {
        return read(key, "item name", Material.STONE, SectionReader::parseMaterial);
    }

    /**
     * Reads a list of item types. Entries that do not exist are skipped.
     *
     * @param key the name of the value
     * @return the items in file order
     */
    public @NotNull List<Material> materials(@NotNull String key) {
        List<Material> result = new ArrayList<>();
        for (String entry : lines(key)) {
            parseMaterial(entry).ifPresentOrElse(result::add, () -> report(key, entry, "item name"));
        }
        return List.copyOf(result);
    }

    /**
     * Reads a colour such as {@code "#FFAA00"} or {@code "gold"}.
     *
     * @param key the name of the value
     * @return the colour
     */
    public @NotNull TextColor color(@NotNull String key) {
        return read(key, "colour such as \"#FFAA00\"", NamedTextColor.WHITE, value -> {
            String text = value.toString();
            TextColor color = text.startsWith("#") ? TextColor.fromHexString(text)
                    : NamedTextColor.NAMES.value(text.toLowerCase(Locale.ROOT));
            return Optional.ofNullable(color);
        });
    }

    /**
     * Records an invalid value.
     *
     * @param key      the name of the value
     * @param value    what is written in the file
     * @param expected what should be there
     */
    public void report(@NotNull String key, @NotNull Object value, @NotNull String expected) {
        problems.add(pathOf(key) + ": \"" + value + "\" is not valid. Expected: " + expected + ".");
    }

    /** Reads the user's value, then the bundled value, then the last resort. */
    private <T> T read(String key, String expected, T lastResort, Function<Object, Optional<T>> parser) {
        Object own = raw(user, key);
        if (own != null) {
            Optional<T> parsed = parser.apply(own);
            if (parsed.isPresent()) {
                return parsed.get();
            }
            report(key, own, expected);
        }
        Object fallback = raw(bundled, key);
        return fallback == null ? lastResort : parser.apply(fallback).orElse(lastResort);
    }

    private String pathOf(String key) {
        return path.isEmpty() ? key : path + '.' + key;
    }

    private static @Nullable Object raw(@Nullable ConfigurationSection section, String key) {
        return section == null ? null : section.get(key);
    }

    private static @Nullable ConfigurationSection sectionOf(@Nullable ConfigurationSection parent, String key) {
        return raw(parent, key) instanceof ConfigurationSection section ? section : null;
    }

    private static Optional<Double> number(Object value) {
        if (value instanceof Number number) {
            return Optional.of(number.doubleValue());
        }
        try {
            return Optional.of(Double.parseDouble(value.toString())).filter(Double::isFinite);
        } catch (NumberFormatException notANumber) {
            return Optional.empty();
        }
    }

    private static <E extends Enum<E>> Optional<E> parseConstant(Object value, Class<E> type) {
        String name = value.toString().trim().replace('-', '_').replace(' ', '_');
        for (E constant : type.getEnumConstants()) {
            if (constant.name().equalsIgnoreCase(name)) {
                return Optional.of(constant);
            }
        }
        return Optional.empty();
    }

    private static Optional<Material> parseMaterial(Object value) {
        return Optional.ofNullable(Material.matchMaterial(value.toString()))
                .filter(material -> material.isItem() && !material.isAir());
    }

    private static String describe(Class<? extends Enum<?>> type) {
        Enum<?>[] constants = type.getEnumConstants();
        if (constants.length > 20) {
            return type.getSimpleName() + " name";
        }
        List<String> names = new ArrayList<>();
        for (Enum<?> constant : constants) {
            names.add(constant.name());
        }
        return "one of " + String.join(", ", names);
    }
}
