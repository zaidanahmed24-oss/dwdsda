package dev.tieredsmp.message;

import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.NotNull;

/** Short names for the MiniMessage placeholders used throughout the plugin. */
public final class Tags {

    private Tags() {
    }

    /**
     * A placeholder for plain text. Formatting inside the value is not interpreted, so player names and other input
     * can never inject colours or click actions.
     *
     * @param name  name of the placeholder without brackets
     * @param value the text, {@code toString()} is used for other types
     * @return the placeholder
     */
    public static @NotNull TagResolver text(@NotNull String name, @NotNull Object value) {
        return Placeholder.unparsed(name, value.toString());
    }

    /**
     * A placeholder for text that is already formatted.
     *
     * @param name  name of the placeholder without brackets
     * @param value the formatted text
     * @return the placeholder
     */
    public static @NotNull TagResolver component(@NotNull String name, @NotNull ComponentLike value) {
        return Placeholder.component(name, value);
    }

    /**
     * A placeholder that also works inside of other tags, for example as the phase of a gradient or the target of a
     * click. The value is interpreted as MiniMessage, so it must never contain input from players.
     *
     * @param name  name of the placeholder without brackets
     * @param value the text to insert before the message is formatted
     * @return the placeholder
     */
    public static @NotNull TagResolver raw(@NotNull String name, @NotNull Object value) {
        return Placeholder.parsed(name, value.toString());
    }
}
