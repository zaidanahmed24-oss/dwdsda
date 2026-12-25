package dev.tieredsmp.command;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.command.CommandCatalog.Access;
import dev.tieredsmp.config.settings.PermissionNodes;
import dev.tieredsmp.gui.ProfileTags;
import dev.tieredsmp.gui.menu.HubMenu;
import dev.tieredsmp.gui.menu.MainMenu;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerProfile;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** The main command. Without arguments it opens a menu, everything else is passed to a {@link SubCommand}. */
public final class TieredSmpCommand implements TabExecutor {

    private static final String CONFIRM = "confirm";
    private static final int LIST_PAGE_SIZE = 10;

    private final PluginServices services;
    private final CommandSupport support;
    private final Map<String, Entry> commands = new LinkedHashMap<>();

    /** A subcommand and who may use it. */
    private record Entry(Access access, SubCommand command) {
    }

    /**
     * Creates the command.
     *
     * @param services the services of the plugin
     */
    public TieredSmpCommand(@NotNull PluginServices services) {
        this.services = services;
        this.support = new CommandSupport(services);
        register("start", Access.ADMIN, (sender, args) -> services.season().start(sender, isConfirmed(args)));
        register("reroll", Access.ADMIN, this::reroll);
        register("randomize", Access.ADMIN, (sender, args) -> services.season().randomize(sender));
        register("reset", Access.ADMIN, (sender, args) -> services.season().reset(sender, isConfirmed(args)));
        register("setrank", Access.ADMIN, this::setRank);
        register("removerank", Access.ADMIN, this::removeRank);
        register("swap", Access.ADMIN, this::swap);
        register("givebonus", Access.ADMIN, this::giveBonus);
        register("reload", Access.ADMIN, (sender, args) -> services.configAdmin().reload(sender));
        register("debug", Access.ADMIN, this::debug);
        register("info", Access.USE, this::info);
        register("list", Access.USE, this::list);
        register("help", Access.USE, (sender, args) -> help(sender));
    }

    private void register(String name, Access access, SubCommand command) {
        commands.put(name, new Entry(access, command));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             @NotNull String @NotNull [] args) {
        if (args.length == 0) {
            openMenu(sender);
            return true;
        }
        Entry entry = commands.get(args[0].toLowerCase(Locale.ROOT));
        if (entry == null) {
            services.messages().send(sender, Message.UNKNOWN_COMMAND);
        } else if (!entry.access().isGranted(sender, permissions())) {
            services.messages().send(sender, Message.NO_PERMISSION);
        } else {
            entry.command().run(sender, List.of(args).subList(1, args.length));
        }
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        String typed = args[args.length - 1];
        if (args.length == 1) {
            return CommandSupport.matching(typed, commands.entrySet().stream()
                    .filter(entry -> entry.getValue().access().isGranted(sender, permissions()))
                    .map(Map.Entry::getKey));
        }
        String name = args[0].toLowerCase(Locale.ROOT);
        Entry entry = commands.get(name);
        if (entry == null || !entry.access().isGranted(sender, permissions())) {
            return List.of();
        }
        return switch (name) {
            case "start", "reset" -> args.length == 2 ? CommandSupport.matching(typed, Stream.of(CONFIRM)) : List.of();
            case "reroll" -> args.length == 2 ? support.suggestOnlinePlayers(typed) : List.of();
            case "setrank" -> args.length == 2 ? support.suggestPlayers(typed) : suggestRanks(args, typed);
            case "givebonus" -> args.length == 2 ? support.suggestOnlinePlayers(typed)
                    : args.length == 3 ? CommandSupport.matching(typed, Stream.of("clear", "1", "5", "10", "20", "40"))
                    : List.of();
            case "removerank", "info" -> args.length == 2 ? support.suggestPlayers(typed) : List.of();
            case "swap" -> args.length <= 3 ? support.suggestPlayers(typed) : List.of();
            case "debug" -> args.length == 2 ? CommandSupport.matching(typed, Stream.of("toggle", "slots"))
                    : args[1].equalsIgnoreCase("slots") ? suggestRanks(args, typed) : List.of();
            default -> List.of();
        };
    }

    private static List<String> suggestRanks(String[] args, String typed) {
        return args.length == 3 ? CommandSupport.matching(typed, Stream.of("1", "5", "10", "20", "40", "100", "1000"))
                : List.of();
    }

    private void openMenu(CommandSender sender) {
        if (!Access.USE.isGranted(sender, permissions()) && !Access.ADMIN.isGranted(sender, permissions())) {
            services.messages().send(sender, Message.NO_PERMISSION);
        } else if (!(sender instanceof Player player)) {
            help(sender);
        } else if (Access.ADMIN.isGranted(player, permissions())) {
            services.gui().open(new MainMenu(services, player));
        } else {
            services.gui().open(new HubMenu(services, player));
        }
    }

    private void reroll(CommandSender sender, List<String> args) {
        if (args.isEmpty()) {
            services.season().reroll(sender, Bukkit.getOnlinePlayers());
        } else {
            support.withOnlinePlayer(sender, args.getFirst(),
                    (player, profile) -> services.season().reroll(sender, List.of(player)));
        }
    }

    private void setRank(CommandSender sender, List<String> args) {
        if (args.size() != 2) {
            support.sendUsage(sender, "setrank");
            return;
        }
        OptionalInt rank = support.readRank(sender, args.get(1));
        if (rank.isPresent()) {
            support.withPlayer(sender, args.get(0),
                    profile -> services.rankAdmin().set(sender, profile, rank.getAsInt()));
        }
    }

    private void removeRank(CommandSender sender, List<String> args) {
        if (args.size() != 1) {
            support.sendUsage(sender, "removerank");
            return;
        }
        support.withPlayer(sender, args.getFirst(), profile -> services.rankAdmin().remove(sender, profile));
    }

    private void swap(CommandSender sender, List<String> args) {
        if (args.size() != 2) {
            support.sendUsage(sender, "swap");
            return;
        }
        support.withPlayer(sender, args.get(0), first -> support.withPlayer(sender, args.get(1),
                second -> services.rankAdmin().swap(sender, first, second)));
    }

    private void giveBonus(CommandSender sender, List<String> args) {
        if (args.isEmpty() || args.size() > 2) {
            support.sendUsage(sender, "givebonus");
            return;
        }
        support.withOnlinePlayer(sender, args.getFirst(), (player, profile) -> {
            if (args.size() == 1) {
                services.rankAdmin().reapplyBonuses(sender, player, profile);
            } else if (args.get(1).equalsIgnoreCase("clear")) {
                services.rankAdmin().endLoan(sender, player);
            } else {
                support.readRank(sender, args.get(1))
                        .ifPresent(rank -> services.rankAdmin().lendBonuses(sender, player, rank));
            }
        });
    }

    private void info(CommandSender sender, List<String> args) {
        if (!args.isEmpty()) {
            support.withPlayer(sender, args.getFirst(), profile -> sendInfo(sender, profile));
        } else if (sender instanceof Player player) {
            services.profiles().of(player).ifPresentOrElse(profile -> sendInfo(sender, profile),
                    () -> services.messages().send(sender, Message.DATA_LOADING));
        } else {
            support.sendUsage(sender, "info");
        }
    }

    private void sendInfo(CommandSender sender, PlayerProfile profile) {
        services.messages().send(sender, Message.INFO, ProfileTags.of(services, profile));
    }

    private void list(CommandSender sender, List<String> args) {
        List<PlayerProfile> ranking = services.ranks().ranking().stream()
                .filter(profile -> !profile.isRankHidden()).toList();
        if (ranking.isEmpty()) {
            services.messages().send(sender, Message.LIST_EMPTY);
            return;
        }
        int pages = (ranking.size() + LIST_PAGE_SIZE - 1) / LIST_PAGE_SIZE;
        int wanted = !args.isEmpty() && args.getFirst().matches("\\d{1,6}") ? Integer.parseInt(args.getFirst()) : 1;
        int page = Math.clamp(wanted, 1, pages);
        services.messages().send(sender, Message.LIST_HEADER, Tags.text("page", page), Tags.text("pages", pages));
        ranking.stream().skip((long) (page - 1) * LIST_PAGE_SIZE).limit(LIST_PAGE_SIZE).forEach(profile ->
                services.messages().send(sender, Message.LIST_ENTRY, ProfileTags.of(services, profile)));
        if (page < pages) {
            services.messages().send(sender, Message.LIST_FOOTER, Tags.raw("next", page + 1));
        }
    }

    private void debug(CommandSender sender, List<String> args) {
        if (args.isEmpty()) {
            services.messages().send(sender, Message.DEBUG_REPORT, services.diagnostics().tags());
        } else if (args.getFirst().equalsIgnoreCase("toggle")) {
            boolean enable = !services.log().isDebug();
            services.configAdmin().set(sender, "general.debug", enable).thenAccept(changed ->
                    services.messages().send(sender, enable ? Message.DEBUG_ENABLED : Message.DEBUG_DISABLED));
        } else if (args.getFirst().equalsIgnoreCase("slots")) {
            previewSlots(sender, args);
        } else {
            support.sendUsage(sender, "debug");
        }
    }

    private void previewSlots(CommandSender sender, List<String> args) {
        if (!(sender instanceof Player player)) {
            services.messages().send(sender, Message.PLAYERS_ONLY);
            return;
        }
        if (services.animations().isCeremonyRunning()) {
            services.messages().send(sender, Message.SEASON_STILL_SPINNING);
            return;
        }
        int special = services.settings().ranks().specialRanks();
        OptionalInt rank = args.size() < 2
                ? OptionalInt.of(RandomGenerator.getDefault().nextInt(1, special + 1))
                : support.readRank(sender, args.get(1));
        if (rank.isPresent()) {
            services.messages().send(sender, Message.DEBUG_PREVIEW, Tags.text("number", rank.getAsInt()));
            services.animations().preview(player, rank.getAsInt(), Math.max(1, services.season().number()));
        }
    }

    private void help(CommandSender sender) {
        services.messages().send(sender, Message.HELP_HEADER, Tags.text("version", services.diagnostics().version()));
        for (CommandCatalog.Entry entry : CommandCatalog.visibleTo(sender, permissions())) {
            // A click writes the command into the chat box, with a space if arguments follow.
            String suggestion = entry.command() + (entry.arguments().isEmpty() ? "" : " ");
            services.messages().send(sender, Message.HELP_ENTRY, Tags.raw("suggestion", suggestion),
                    Tags.text("command", entry.usage()),
                    Tags.text("description", entry.description(services.settings())));
        }
    }

    private static boolean isConfirmed(List<String> args) {
        return !args.isEmpty() && args.getFirst().equalsIgnoreCase(CONFIRM);
    }

    private PermissionNodes permissions() {
        return services.settings().permissions();
    }
}
