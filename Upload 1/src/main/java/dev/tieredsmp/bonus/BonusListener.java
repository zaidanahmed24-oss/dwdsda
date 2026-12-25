package dev.tieredsmp.bonus;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.BonusSettings;
import dev.tieredsmp.player.ProfileManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.jetbrains.annotations.NotNull;

/** Applies the potion, XP and respawn part of the bonuses while the game runs. */
public final class BonusListener implements Listener {

    private final Plugin plugin;
    private final ConfigManager config;
    private final ProfileManager profiles;
    private final BonusManager bonuses;

    /** True while this class adds an effect itself, so the same effect is not made longer twice. */
    private boolean applyingEffect;

    /**
     * Creates the listener.
     *
     * @param plugin   owner of delayed tasks
     * @param config   the settings
     * @param profiles player data
     * @param bonuses  knows the bonuses of every player
     */
    public BonusListener(@NotNull Plugin plugin, @NotNull ConfigManager config, @NotNull ProfileManager profiles,
                         @NotNull BonusManager bonuses) {
        this.plugin = plugin;
        this.config = config;
        this.profiles = profiles;
        this.bonuses = bonuses;
    }

    /**
     * Makes new potion effects last longer. This covers every source: potions, splash potions, food, beacons, commands
     * and other plugins.
     *
     * <p>The duration of an effect cannot be changed inside the event. The effect is cancelled and added again with
     * the longer duration instead, which keeps strength, particles and icon as they were.
     *
     * @param event the new effect
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPotionEffect(@NotNull EntityPotionEffectEvent event) {
        PotionEffect effect = event.getNewEffect();
        if (applyingEffect || effect == null || !(event.getEntity() instanceof Player player)) {
            return;
        }
        BonusSettings.PotionDuration settings = config.current().bonuses().potionDuration();
        if (!settings.enabled() || settings.ignoredCauses().contains(event.getCause())) {
            return;
        }
        double multiplier = bonuses.of(player).potionMultiplier();
        // Infinite effects cannot last longer, and instant ones (healing, harming) have no duration.
        if (multiplier <= 1.0 || effect.isInfinite() || effect.getType().isInstant()) {
            return;
        }
        if (!settings.includeHarmful() && effect.getType().getCategory() == PotionEffectTypeCategory.HARMFUL) {
            return;
        }
        PotionEffect longer = effect.withDuration(
                (int) Math.min(Math.round(effect.getDuration() * multiplier), Integer.MAX_VALUE));
        if (event.getCause() == EntityPotionEffectEvent.Cause.COMMAND) {
            // The /effect command would report a failure if its effect was cancelled. It is replaced a tick later.
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.hasPotionEffect(longer.getType())) {
                    apply(player, longer);
                }
            });
            return;
        }
        event.setCancelled(true);
        apply(player, longer);
    }

    private void apply(Player player, PotionEffect effect) {
        applyingEffect = true;
        try {
            player.addPotionEffect(effect);
        } finally {
            applyingEffect = false;
        }
    }

    /**
     * Gives more XP from orbs.
     *
     * @param event the XP gain
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onExperience(@NotNull PlayerExpChangeEvent event) {
        if (event.getAmount() <= 0) {
            return;
        }
        profiles.of(event.getPlayer()).ifPresent(profile -> {
            double multiplier = bonuses.of(profile).experienceMultiplier();
            if (multiplier > 1.0) {
                event.setAmount(profile.applyExperienceBonus(event.getAmount(), multiplier));
            }
        });
    }

    /**
     * Restores the bonus hearts after a death.
     *
     * @param event the respawn
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(@NotNull PlayerPostRespawnEvent event) {
        bonuses.refreshAfterRespawn(event.getPlayer());
    }
}
