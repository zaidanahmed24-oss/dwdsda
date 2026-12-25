package dev.tieredsmp.command;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerProfile;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Things several commands have in common: finding players, reading numbers and suggesting arguments. */
final class CommandSupport {

    /** More suggestions than this do not help anybody. */
    private static final int MAX_SUGGESTIONS = 60;

    private final PluginServices services;

    CommandSupport(@NotNull PluginServices services) {
        this.services = services;
    }

    /**
     * Finds a player who may be offline and runs an action. If there is no such player, the sender is told.
     *
     * @param sender who typed the command
     * @param name   the player's name
     * @param action receives the player on the main thread
     */
    void withPlayer(@NotNull CommandSender sender, @NotNull String name, @NotNull Consumer<PlayerProfile> action) {
        services.profiles().lookup(name).whenComplete((found, error) -> {
            if (error != null) {
                services.messages().send(sender, Message.STORAGE_ERROR);
            } else if (found.isEmpty()) {
                services.messages().send(sender, Message.PLAYER_NOT_FOUND, Tags.text("input", name));
            } else {
                action.accept(found.get());
            }
        });
    }

    /**
     * Finds a player who has to be online and runs an action. Otherwise the sender is told.
     *
     * @param sender who typed the command
     * @param name   the player's name
     * @param action receives the player and the player's data
     */
    void withOnlinePlayer(@NotNull CommandSender sender, @NotNull String name,
                          @NotNull BiConsumer<Player, PlayerProfile> action) {
        Player player = Bukkit.getPlayerExact(name);
        if (player == null) {
            services.messages().send(sender, Message.PLAYER_NOT_ONLINE, Tags.text("player", name));
            return;
        }
        services.profiles().of(player).ifPresentOrElse(profile -> action.accept(player, profile),
                () -> services.messages().send(sender, Message.DATA_LOADING));
    }

    /**
     * Reads a rank. If it is not a valid rank, the sender is told.
     *
     * @param sender who typed the command
     * @param input  the text
     * @return the rank, or empty if it is not valid
     */
    @NotNull OptionalInt readRank(@NotNull CommandSender sender, @NotNull String input) {
        String number = input.startsWith("#") ? input.substring(1) : input;
        if (number.matches("\\d{1,5}") && services.settings().ranks().isValid(Integer.parseInt(number))) {
            return OptionalInt.of(Integer.parseInt(number));
        }
        services.messages().send(sender, Message.INVALID_RANK,
                Tags.text("max", services.settings().ranks().maxRank()));
        return OptionalInt.empty();
    }

    /**
     * Shows how a command is used.
     *
     * @param sender who typed the command
     * @param id     name of the command in the {@link CommandCatalog}
     */
    void sendUsage(@NotNull CommandSender sender, @NotNull String id) {
        CommandCatalog.ENTRIES.stream().filter(entry -> entry.id().equals(id)).findFirst().ifPresent(entry ->
                services.messages().send(sender, Message.USAGE, Tags.text("usage", entry.usage())));
    }

    /**
     * Suggests player names: everyone online and everyone with a rank.
     *
     * @param typed what was typed so far
     * @return the matching names
     */
    @NotNull List<String> suggestPlayers(@NotNull String typed) {
        return matching(typed, services.profiles().loaded().stream()
                .filter(profile -> profile.isOnline() || profile.hasRank()).map(PlayerProfile::name));
    }

    /**
     * Suggests names of online players.
     *
     * @param typed what was typed so far
     * @return the matching names
     */
    @NotNull List<String> suggestOnlinePlayers(@NotNull String typed) {
        return matching(typed, Bukkit.getOnlinePlayers().stream().map(Player::getName));
    }

    /**
     * Keeps the options that start with what was typed.
     *
     * @param typed   what was typed so far
     * @param options all options
     * @return the matching options in alphabetical order
     */
    static @NotNull List<String> matching(@NotNull String typed, @NotNull Stream<String> options) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        return options.filter(option -> option.toLowerCase(Locale.ROOT).startsWith(prefix)).distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER).limit(MAX_SUGGESTIONS).toList();
    }
}
