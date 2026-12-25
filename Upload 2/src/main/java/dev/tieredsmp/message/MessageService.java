package dev.tieredsmp.message;

import dev.tieredsmp.config.ConfigManager;
import java.util.List;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

/** Turns the MiniMessage texts of the config into components and sends them. */
public final class MessageService {

    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final ConfigManager config;
    private volatile TagResolver prefix = TagResolver.empty();

    /**
     * Creates the service.
     *
     * @param config source of all texts
     */
    public MessageService(@NotNull ConfigManager config) {
        this.config = config;
        config.onChange(current ->
                prefix = Tags.component("prefix", miniMessage.deserialize(current.general().prefix())));
    }

    /**
     * Formats any MiniMessage text.
     *
     * @param template the text
     * @param tags     values for the placeholders in the text
     * @return the formatted text
     */
    public @NotNull Component format(@NotNull String template, @NotNull TagResolver... tags) {
        return miniMessage.deserialize(template, TagResolver.resolver(prefix, TagResolver.resolver(tags)));
    }

    /**
     * Formats a text for an item. Minecraft writes item texts in italics unless told otherwise.
     *
     * @param template the text
     * @param tags     values for the placeholders in the text
     * @return the formatted text
     */
    public @NotNull Component formatItemText(@NotNull String template, @NotNull TagResolver... tags) {
        return format(template, tags).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /**
     * Formats a message line by line.
     *
     * @param message the message
     * @param tags    values for the placeholders in the text
     * @return the lines, empty if the message is switched off
     */
    public @NotNull List<Component> lines(@NotNull Message message, @NotNull TagResolver... tags) {
        List<String> templates = config.current().message(message);
        if (templates.stream().allMatch(String::isEmpty)) {
            return List.of();
        }
        return templates.stream().map(template -> format(template, tags)).toList();
    }

    /**
     * Formats a message as one component. The lines of longer messages are separated by line breaks.
     *
     * @param message the message
     * @param tags    values for the placeholders in the text
     * @return the formatted message, empty if it is switched off
     */
    public @NotNull Component get(@NotNull Message message, @NotNull TagResolver... tags) {
        List<Component> lines = lines(message, tags);
        return lines.size() == 1 ? lines.getFirst() : Component.join(JoinConfiguration.newlines(), lines);
    }

    /**
     * Returns the unformatted text of a one-line message.
     *
     * @param message the message
     * @return the text as written in the config
     */
    public @NotNull String raw(@NotNull Message message) {
        List<String> templates = config.current().message(message);
        return templates.isEmpty() ? "" : templates.getFirst();
    }

    /**
     * Sends a message, unless it is switched off.
     *
     * @param receiver who gets the message
     * @param message  the message
     * @param tags     values for the placeholders in the text
     */
    public void send(@NotNull Audience receiver, @NotNull Message message, @NotNull TagResolver... tags) {
        lines(message, tags).forEach(receiver::sendMessage);
    }

    /**
     * Sends a message to everyone online and to the console, unless it is switched off.
     *
     * @param message the message
     * @param tags    values for the placeholders in the text
     */
    public void broadcast(@NotNull Message message, @NotNull TagResolver... tags) {
        send(Audience.audience(Audience.audience(Bukkit.getOnlinePlayers()), Bukkit.getConsoleSender()), message, tags);
    }
}
