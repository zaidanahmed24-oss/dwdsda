package dev.tieredsmp.integration;

import dev.tieredsmp.api.PlayerRankChangeEvent;
import dev.tieredsmp.api.PlayerRankRevealEvent;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.player.ProfileManager;
import dev.tieredsmp.rank.RankFormatter;
import dev.tieredsmp.rank.RankTier;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.context.ContextCalculator;
import net.luckperms.api.context.ContextConsumer;
import net.luckperms.api.context.ContextSet;
import net.luckperms.api.context.ImmutableContextSet;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Makes ranks available as LuckPerms contexts.
 *
 * <p>With them a permission can depend on the rank, for example:
 * {@code /lp group default permission set essentials.fly true tieredsmp:tier=mythic}
 *
 * <p>This class must only be loaded while LuckPerms is installed.
 */
final class LuckPermsContexts implements ContextCalculator<Player>, Listener {

    private static final String RANK = "tieredsmp:rank";
    private static final String TIER = "tieredsmp:tier";
    private static final String SPECIAL = "tieredsmp:special";

    private final LuckPerms luckPerms = LuckPermsProvider.get();
    private final ConfigManager config;
    private final ProfileManager profiles;
    private final RankFormatter formatter;

    LuckPermsContexts(@NotNull ConfigManager config, @NotNull ProfileManager profiles,
                      @NotNull RankFormatter formatter) {
        this.config = config;
        this.profiles = profiles;
        this.formatter = formatter;
    }

    void register() {
        luckPerms.getContextManager().registerCalculator(this);
    }

    void unregister() {
        luckPerms.getContextManager().unregisterCalculator(this);
    }

    @Override
    public void calculate(@NotNull Player target, @NotNull ContextConsumer consumer) {
        int rank = profiles.of(target).map(profile -> profile.visibleRank()).orElse(0);
        RankTier tier = formatter.tier(rank);
        consumer.accept(RANK, rank == 0 ? "none" : Integer.toString(rank));
        consumer.accept(TIER, tier == null ? "none" : tier.id());
        consumer.accept(SPECIAL, Boolean.toString(config.current().ranks().isSpecial(rank)));
    }

    @Override
    public @NotNull ContextSet estimatePotentialContexts() {
        ImmutableContextSet.Builder contexts = ImmutableContextSet.builder().add(SPECIAL, "true")
                .add(SPECIAL, "false").add(TIER, "none");
        config.current().ranks().tiers().forEach(tier -> contexts.add(TIER, tier.id()));
        return contexts.build();
    }

    /**
     * Tells LuckPerms that permissions may be different now.
     *
     * @param event the change
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRankChange(@NotNull PlayerRankChangeEvent event) {
        Player player = Bukkit.getPlayer(event.getPlayerId());
        if (player != null) {
            luckPerms.getContextManager().signalContextUpdate(player);
        }
    }

    /**
     * Tells LuckPerms that a hidden rank became active.
     *
     * @param event the reveal
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRankReveal(@NotNull PlayerRankRevealEvent event) {
        luckPerms.getContextManager().signalContextUpdate(event.getPlayer());
    }
}
