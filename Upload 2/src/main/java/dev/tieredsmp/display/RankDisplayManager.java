package dev.tieredsmp.display;

import dev.tieredsmp.api.PlayerRankChangeEvent;
import dev.tieredsmp.api.PlayerRankRevealEvent;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.DisplaySettings;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerProfile;
import dev.tieredsmp.player.ProfileManager;
import dev.tieredsmp.rank.RankFormatter;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Shows ranks in the tab list, above players' heads and in chat. */
public final class RankDisplayManager implements Listener {

    /** All scoreboard teams of the plugin start with this, so they are never confused with teams of other plugins. */
    private static final String TEAM_PREFIX = "tieredsmp_";

    /**
     * Players updated in one tick. The server sends every change of a name to everyone, so 300 changes at once would be
     * 90,000 packets. The others follow in the next ticks.
     */
    private static final int UPDATES_PER_TICK = 10;

    private final Plugin plugin;
    private final ConfigManager config;
    private final ProfileManager profiles;
    private final RankFormatter formatter;
    private final MessageService messages;

    /** The names in the tab list that were changed by the plugin and have to be restored one day. */
    private final Map<UUID, Component> tabNames = new HashMap<>();

    /** Players who still have to be updated, in the order of their changes. */
    private final Set<UUID> waiting = new LinkedHashSet<>();
    private @Nullable BukkitTask task;
    private int budgetTick = -1;
    private int budget;

    /**
     * Creates the manager.
     *
     * @param plugin    owner of delayed updates
     * @param config    the settings
     * @param profiles  player data
     * @param formatter writes ranks
     * @param messages  formats texts
     */
    public RankDisplayManager(@NotNull Plugin plugin, @NotNull ConfigManager config, @NotNull ProfileManager profiles,
                              @NotNull RankFormatter formatter, @NotNull MessageService messages) {
        this.plugin = plugin;
        this.config = config;
        this.profiles = profiles;
        this.formatter = formatter;
        this.messages = messages;
        // Teams are stored in the world. After a crash some of them may still be there.
        removeTeams();
        config.onChange(changed -> Bukkit.getOnlinePlayers().forEach(this::update));
    }

    /**
     * Shows the current rank of a player everywhere. Happens at once, or within the next ticks if many players change
     * at the same time.
     *
     * @param player the player
     */
    public void update(@NotNull Player player) {
        waiting.add(player.getUniqueId());
        updateWaiting();
        // While the server stops there is no next tick, and all names are restored anyway.
        if (!waiting.isEmpty() && task == null && plugin.isEnabled()) {
            task = Bukkit.getScheduler().runTaskTimer(plugin, this::updateWaiting, 1L, 1L);
        }
    }

    private void updateWaiting() {
        if (budgetTick != Bukkit.getCurrentTick()) {
            budgetTick = Bukkit.getCurrentTick();
            budget = UPDATES_PER_TICK;
        }
        Iterator<UUID> next = waiting.iterator();
        while (budget > 0 && next.hasNext()) {
            Player player = Bukkit.getPlayer(next.next());
            next.remove();
            if (player != null) {
                budget--;
                profiles.of(player).ifPresent(profile -> {
                    updateTabList(player, profile);
                    updateNameTag(player, profile);
                });
            }
        }
        if (waiting.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    /**
     * Forgets a player who left.
     *
     * @param player the player
     */
    public void handleQuit(@NotNull Player player) {
        waiting.remove(player.getUniqueId());
        tabNames.remove(player.getUniqueId());
        leaveTeam(player);
    }

    /** Restores all names. Called while the plugin is stopping. */
    public void shutdown() {
        waiting.clear();
        Bukkit.getOnlinePlayers().forEach(this::resetTabList);
        removeTeams();
    }

    /**
     * Updates a player whose rank changed.
     *
     * @param event the change
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onRankChange(@NotNull PlayerRankChangeEvent event) {
        Player player = Bukkit.getPlayer(event.getPlayerId());
        if (player != null) {
            update(player);
        }
    }

    /**
     * Updates a player who saw the result of the slot machine.
     *
     * @param event the reveal
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onRankReveal(@NotNull PlayerRankRevealEvent event) {
        update(event.getPlayer());
    }

    /**
     * Writes the rank in front of chat messages.
     *
     * @param event the chat message
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(@NotNull AsyncChatEvent event) {
        DisplaySettings.Chat settings = config.current().display().chat();
        if (!settings.enabled()) {
            return;
        }
        profiles.of(event.getPlayer()).ifPresent(profile -> event.renderer(ChatRenderer.viewerUnaware(
                (source, name, message) -> messages.format(settings.format(), rankTags(profile),
                        Tags.component("player", name), Tags.component("message", message)))));
    }

    private void updateTabList(Player player, PlayerProfile profile) {
        DisplaySettings.TabList settings = config.current().display().tabList();
        if (!settings.enabled()) {
            resetTabList(player);
            return;
        }
        // Every change is sent to all players, so values that stay the same are not set again.
        Component name = messages.format(settings.format(), rankTags(profile), Tags.text("player", player.getName()));
        if (!name.equals(tabNames.put(player.getUniqueId(), name))) {
            player.playerListName(name);
        }
        int rank = profile.visibleRank();
        // Minecraft shows higher numbers first.
        int order = settings.sortByRank() && rank > 0
                ? Math.max(0, config.current().ranks().maxRank() + 1 - rank) : 0;
        if (order != player.getPlayerListOrder()) {
            player.setPlayerListOrder(order);
        }
    }

    private void resetTabList(Player player) {
        if (tabNames.remove(player.getUniqueId()) != null) {
            player.playerListName(null);
            player.setPlayerListOrder(0);
        }
    }

    private void updateNameTag(Player player, PlayerProfile profile) {
        DisplaySettings.NameTag settings = config.current().display().nameTag();
        int rank = profile.visibleRank();
        boolean visible = settings.enabled() && rank > 0
                && (settings.showVanillaRanks() || config.current().ranks().isSpecial(rank));
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team current = scoreboard.getEntryTeam(player.getName());
        if (current != null && !isOurs(current)) {
            return;
        }
        if (!visible) {
            leaveTeam(player);
            return;
        }
        String name = TEAM_PREFIX + rank;
        Team team = scoreboard.getTeam(name);
        if (team == null) {
            team = scoreboard.registerNewTeam(name);
        }
        Component prefix = messages.format(settings.prefix(), rankTags(profile));
        if (!prefix.equals(team.prefix())) {
            team.prefix(prefix);
        }
        if (current == null || !current.getName().equals(name)) {
            leaveTeam(player);
            team.addEntry(player.getName());
        }
    }

    private void leaveTeam(Player player) {
        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getEntryTeam(player.getName());
        if (team != null && isOurs(team)) {
            team.removeEntry(player.getName());
            if (team.getEntries().isEmpty()) {
                team.unregister();
            }
        }
    }

    private void removeTeams() {
        List.copyOf(Bukkit.getScoreboardManager().getMainScoreboard().getTeams()).stream()
                .filter(RankDisplayManager::isOurs).forEach(Team::unregister);
    }

    private static boolean isOurs(Team team) {
        return team.getName().startsWith(TEAM_PREFIX);
    }

    /** Shows question marks while the slot machine is still spinning. */
    private TagResolver rankTags(PlayerProfile profile) {
        if (profile.isRankHidden()) {
            return TagResolver.resolver(Tags.component("rank", messages.get(Message.LABEL_HIDDEN_RANK)),
                    Tags.component("tier", messages.get(Message.LABEL_NO_TIER)), Tags.text("number", "?"));
        }
        return formatter.tags(profile.rank());
    }
}
