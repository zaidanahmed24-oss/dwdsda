package dev.tieredsmp.rank;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import dev.tieredsmp.animation.AnimationManager;
import dev.tieredsmp.animation.RankTitleAnimation;
import dev.tieredsmp.api.RankChangeCause;
import dev.tieredsmp.api.RankSwapEvent;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.PluginConfig;
import dev.tieredsmp.config.settings.SwapSettings;
import dev.tieredsmp.effect.EffectPlayer;
import dev.tieredsmp.effect.ParticleCue;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.effect.SoundEffect;
import dev.tieredsmp.integration.RewardService;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerProfile;
import dev.tieredsmp.player.ProfileManager;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

/** Counts kills and deaths and lets players take over ranks by killing their owners. */
public final class RankSwapListener implements Listener {

    private final ConfigManager config;
    private final ProfileManager profiles;
    private final RankManager ranks;
    private final RankFormatter formatter;
    private final AnimationManager animations;
    private final MessageService messages;
    private final EffectPlayer effects;
    private final Supplier<RewardService> rewards;

    /** Titles for players who are looking at the death screen right now. */
    private final Map<UUID, RankTitleAnimation.Content> afterRespawn = new HashMap<>();

    /** Pairs of players who swapped ranks a short time ago. */
    private Cache<Set<UUID>, Boolean> recentSwaps = CacheBuilder.newBuilder().maximumSize(0).build();

    /**
     * Creates the listener.
     *
     * @param config     the settings
     * @param profiles   player data
     * @param ranks      changes ranks
     * @param formatter  writes ranks
     * @param animations shows titles
     * @param messages   sends messages
     * @param effects    plays sounds
     * @param rewards    pays money
     */
    public RankSwapListener(@NotNull ConfigManager config, @NotNull ProfileManager profiles,
                            @NotNull RankManager ranks, @NotNull RankFormatter formatter,
                            @NotNull AnimationManager animations, @NotNull MessageService messages,
                            @NotNull EffectPlayer effects, @NotNull Supplier<RewardService> rewards) {
        this.config = config;
        this.profiles = profiles;
        this.ranks = ranks;
        this.formatter = formatter;
        this.animations = animations;
        this.messages = messages;
        this.effects = effects;
        this.rewards = rewards;
        config.onChange(changed -> recentSwaps = CacheBuilder.newBuilder()
                .expireAfterWrite(Duration.ofSeconds(changed.swap().cooldownSeconds())).build());
    }

    /**
     * Handles every death. Runs last, so deaths that another plugin prevented do not count.
     *
     * @param event the death
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(@NotNull PlayerDeathEvent event) {
        Player victim = event.getPlayer();
        Player killer = victim.getKiller();
        Optional<PlayerProfile> victimProfile = profiles.of(victim);
        victimProfile.ifPresent(PlayerProfile::countDeath);
        if (killer == null || killer.equals(victim)) {
            return;
        }
        Optional<PlayerProfile> killerProfile = profiles.of(killer);
        killerProfile.ifPresent(PlayerProfile::countKill);
        if (victimProfile.isPresent() && killerProfile.isPresent()
                && canSwap(killer, killerProfile.get(), victim, victimProfile.get())) {
            swap(killer, killerProfile.get(), victim, victimProfile.get());
        }
    }

    /**
     * Shows the victim what happened as soon as the death screen is gone.
     *
     * @param event the respawn
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(@NotNull PlayerPostRespawnEvent event) {
        RankTitleAnimation.Content content = afterRespawn.remove(event.getPlayer().getUniqueId());
        if (content != null) {
            animations.start(new RankTitleAnimation(event.getPlayer(), effects, content));
        }
    }

    /**
     * Forgets titles nobody will see any more.
     *
     * @param event the player who left
     */
    @EventHandler
    public void onQuit(@NotNull PlayerQuitEvent event) {
        afterRespawn.remove(event.getPlayer().getUniqueId());
    }

    private boolean canSwap(Player killer, PlayerProfile killerProfile, Player victim, PlayerProfile victimProfile) {
        PluginConfig current = config.current();
        SwapSettings settings = current.swap();
        if (!settings.enabled() || settings.disabledWorlds().contains(victim.getWorld().getName())) {
            return false;
        }
        // A player without any rank does not take part, so there is nothing to win from them.
        if (!victimProfile.hasRank() || killerProfile.isRankHidden() || victimProfile.isRankHidden()) {
            return false;
        }
        if (!current.ranks().isSpecial(killerProfile.rank()) && !current.ranks().isSpecial(victimProfile.rank())) {
            return false;
        }
        if (settings.mode() == SwapSettings.Mode.UPGRADE_ONLY && !isUpgrade(killerProfile, victimProfile)) {
            return false;
        }
        String bypass = current.permissions().bypass();
        if (killer.hasPermission(bypass) || victim.hasPermission(bypass)) {
            return false;
        }
        Set<UUID> pair = Set.of(killer.getUniqueId(), victim.getUniqueId());
        if (settings.cooldownSeconds() > 0 && recentSwaps.getIfPresent(pair) != null) {
            return false;
        }
        RankSwapEvent event = new RankSwapEvent(killer, victim, killerProfile.rank(), victimProfile.rank());
        if (!event.callEvent()) {
            return false;
        }
        if (settings.cooldownSeconds() > 0) {
            recentSwaps.put(pair, Boolean.TRUE);
        }
        return true;
    }

    private static boolean isUpgrade(PlayerProfile killer, PlayerProfile victim) {
        return !killer.hasRank() || victim.rank() < killer.rank();
    }

    private void swap(Player killer, PlayerProfile killerProfile, Player victim, PlayerProfile victimProfile) {
        int killerRank = killerProfile.rank();
        int victimRank = victimProfile.rank();
        boolean upgrade = isUpgrade(killerProfile, victimProfile);
        // Counted first, so statistics and ranks are saved in the same step.
        killerProfile.countSwap(upgrade);
        victimProfile.countSwap(!upgrade);
        ranks.swap(killerProfile, victimProfile, RankChangeCause.KILL);

        messages.broadcast(upgrade ? Message.SWAP_BROADCAST : Message.SWAP_BROADCAST_DOWNGRADE,
                Tags.text("killer", killerProfile.name()), Tags.text("victim", victimProfile.name()),
                formatter.tags(victimRank), Tags.component("old_rank", formatter.rank(killerRank)));
        effects.playToEveryone(SoundCue.RANK_SWAP_EVERYONE);

        TagResolver victimTags = TagResolver.resolver(formatter.tags(killerRank),
                Tags.component("old_rank", formatter.rank(victimRank)), Tags.text("killer", killerProfile.name()));
        messages.send(victim, upgrade ? Message.SWAP_VICTIM : Message.RANK_NOW, victimTags);

        animations.start(new RankTitleAnimation(killer, effects,
                content(victimRank, upgrade, upgrade ? Message.SWAP_TITLE_STOLEN : Message.SWAP_TITLE_TRADED,
                        victimProfile)));
        afterRespawn.put(victim.getUniqueId(), content(killerRank, !upgrade,
                upgrade ? Message.SWAP_TITLE_LOST : Message.SWAP_TITLE_TRADED, killerProfile));

        if (upgrade) {
            rewards.get().pay(killer, config.current().swap().stealReward());
        }
    }

    private RankTitleAnimation.Content content(int newRank, boolean gotBetter, Message subtitle, PlayerProfile other) {
        SoundCue sound = gotBetter ? SoundCue.RANK_STOLEN : SoundCue.RANK_LOST;
        return new RankTitleAnimation.Content(formatter.rank(newRank),
                messages.get(subtitle, Tags.text("player", other.name())), formatter.color(newRank),
                config.current().ranks().maxRank(),
                config.current().sounds().getOrDefault(sound, SoundEffect.SILENT),
                gotBetter ? ParticleCue.RANK_STOLEN : ParticleCue.RANK_LOST, gotBetter);
    }
}
