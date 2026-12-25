package dev.tieredsmp.bonus;

import dev.tieredsmp.api.PlayerRankChangeEvent;
import dev.tieredsmp.api.PlayerRankRevealEvent;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.player.PlayerProfile;
import dev.tieredsmp.player.ProfileManager;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Knows which bonuses a player has and keeps the player's maximum health up to date.
 *
 * <p>Hearts are added with an attribute modifier instead of changing the base value. The modifier has a fixed name, so
 * it can always be found and removed again, and other plugins can change the maximum health at the same time.
 */
public final class BonusManager implements Listener {

    /** Two health points are one heart. */
    private static final double HEALTH_PER_HEART = 2.0;

    /** Differences smaller than this are rounding errors. */
    private static final double TOLERANCE = 1.0e-6;

    private final ConfigManager config;
    private final ProfileManager profiles;
    private final NamespacedKey healthKey;

    /** Bonuses lent by an admin with {@code /tieredsmp givebonus}, by player. They end when the player leaves. */
    private final Map<UUID, Integer> lentRanks = new HashMap<>();

    /**
     * Creates the manager.
     *
     * @param config    the settings
     * @param profiles  player data
     * @param healthKey name of the health modifier
     */
    public BonusManager(@NotNull ConfigManager config, @NotNull ProfileManager profiles,
                        @NotNull NamespacedKey healthKey) {
        this.config = config;
        this.profiles = profiles;
        this.healthKey = healthKey;
        config.onChange(changed -> refreshAll());
    }

    /**
     * Returns the active bonuses of a player.
     *
     * @param profile the player
     * @return the bonuses, {@link RankBonus#NONE} while the slot machine is still spinning
     */
    public @NotNull RankBonus of(@NotNull PlayerProfile profile) {
        Integer lent = lentRanks.get(profile.uniqueId());
        return config.current().bonusTable().of(lent != null ? lent : profile.visibleRank());
    }

    /**
     * Returns the active bonuses of an online player.
     *
     * @param player the player
     * @return the bonuses, {@link RankBonus#NONE} while the player's data is still loading
     */
    public @NotNull RankBonus of(@NotNull Player player) {
        return profiles.of(player).map(this::of).orElse(RankBonus.NONE);
    }

    /**
     * Lends the bonuses of a rank to a player until the player leaves.
     *
     * @param player the player
     * @param rank   the rank whose bonuses are used
     */
    public void lend(@NotNull Player player, int rank) {
        lentRanks.put(player.getUniqueId(), rank);
        apply(player);
    }

    /**
     * Ends a loan.
     *
     * @param player the player
     * @return {@code true} if the player had lent bonuses
     */
    public boolean endLoan(@NotNull Player player) {
        boolean had = lentRanks.remove(player.getUniqueId()) != null;
        apply(player);
        return had;
    }

    /**
     * Brings the maximum health of a player in line with the player's bonuses. Does nothing if it already fits or if
     * the player's data is still loading, so it can be called at any time.
     *
     * @param player the player
     */
    public void apply(@NotNull Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.MAX_HEALTH);
        Optional<PlayerProfile> profile = profiles.of(player);
        if (attribute == null || profile.isEmpty()) {
            return;
        }
        double wanted = (of(profile.get()).hearts() - RankBonus.VANILLA_HEARTS) * HEALTH_PER_HEART;
        AttributeModifier existing = attribute.getModifier(healthKey);
        double active = existing == null ? 0.0 : existing.getAmount();
        if (Math.abs(wanted - active) < TOLERANCE) {
            return;
        }

        double oldMaximum = attribute.getValue();
        if (existing != null) {
            attribute.removeModifier(healthKey);
        }
        if (wanted > TOLERANCE) {
            attribute.addModifier(new AttributeModifier(healthKey, wanted, AttributeModifier.Operation.ADD_NUMBER));
        }
        double newMaximum = attribute.getValue();
        if (player.isDead()) {
            // The health is filled on respawn, see refreshAfterRespawn.
            return;
        }
        if (player.getHealth() > newMaximum) {
            player.setHealth(newMaximum);
        } else if (newMaximum > oldMaximum && config.current().bonuses().hearts().healNewHearts()) {
            player.setHealth(Math.min(newMaximum, player.getHealth() + newMaximum - oldMaximum));
        }
    }

    /** Applies the bonuses of everyone online, for example after a reload. */
    public void refreshAll() {
        Bukkit.getOnlinePlayers().forEach(this::apply);
    }

    /**
     * Forgets a player who left.
     *
     * @param player the player
     */
    public void handleQuit(@NotNull Player player) {
        lentRanks.remove(player.getUniqueId());
    }

    /**
     * Applies the bonuses to a player who just respawned. Players respawn with full health, so bonus hearts that are
     * added now are filled too.
     *
     * @param player the player
     */
    public void refreshAfterRespawn(@NotNull Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.MAX_HEALTH);
        if (attribute == null || player.isDead()) {
            return;
        }
        boolean wasFull = player.getHealth() >= attribute.getValue() - TOLERANCE;
        apply(player);
        if (wasFull) {
            player.setHealth(attribute.getValue());
        }
    }

    /**
     * Updates a player whose rank changed.
     *
     * @param event the change
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onRankChange(@NotNull PlayerRankChangeEvent event) {
        Player player = Bukkit.getPlayer(event.getPlayerId());
        if (player != null) {
            apply(player);
        }
    }

    /**
     * Updates a player who saw the result of the slot machine.
     *
     * @param event the reveal
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onRankReveal(@NotNull PlayerRankRevealEvent event) {
        apply(event.getPlayer());
    }
}
