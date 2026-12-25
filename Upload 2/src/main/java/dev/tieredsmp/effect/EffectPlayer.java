package dev.tieredsmp.effect;

import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.player.PlayerPreference;
import dev.tieredsmp.player.ProfileManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Plays the configured sounds and particles. Players who switched them off get nothing. */
public final class EffectPlayer {

    /** Distance in blocks in which other players see the particles of a player. */
    private static final double VIEW_DISTANCE = 32.0;

    private final Plugin plugin;
    private final ConfigManager config;
    private final ProfileManager profiles;

    /**
     * Creates the effect player.
     *
     * @param plugin   owner of delayed sounds
     * @param config   the settings
     * @param profiles knows who switched effects off
     */
    public EffectPlayer(@NotNull Plugin plugin, @NotNull ConfigManager config, @NotNull ProfileManager profiles) {
        this.plugin = plugin;
        this.config = config;
        this.profiles = profiles;
    }

    /**
     * Plays a sound to one player.
     *
     * @param player who hears it
     * @param cue    the sound
     */
    public void play(@NotNull Player player, @NotNull SoundCue cue) {
        play(player, cue, 1.0f);
    }

    /**
     * Plays a sound to one player with a changed pitch.
     *
     * @param player      who hears it
     * @param cue         the sound
     * @param pitchFactor factor for the configured pitch
     */
    public void play(@NotNull Player player, @NotNull SoundCue cue, float pitchFactor) {
        play(player, config.current().sounds().getOrDefault(cue, SoundEffect.SILENT), pitchFactor);
    }

    /**
     * Plays any sound effect to one player.
     *
     * @param player      who hears it
     * @param effect      the sounds
     * @param pitchFactor factor for the configured pitch
     */
    public void play(@NotNull Player player, @NotNull SoundEffect effect, float pitchFactor) {
        if (effect.notes().isEmpty() || !wants(player, PlayerPreference.SOUNDS)) {
            return;
        }
        for (SoundEffect.Note note : effect.notes()) {
            Sound sound = note.toSound(pitchFactor);
            if (note.delayTicks() == 0) {
                player.playSound(sound);
            } else if (plugin.isEnabled()) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> player.playSound(sound), note.delayTicks());
            }
        }
    }

    /**
     * Plays a sound to everyone online.
     *
     * @param cue the sound
     */
    public void playToEveryone(@NotNull SoundCue cue) {
        Bukkit.getOnlinePlayers().forEach(player -> play(player, cue));
    }

    /**
     * Finds out who sees the particles around a player.
     *
     * @param center the player
     * @param shared whether players nearby see them too
     * @return the viewers who have particles switched on
     */
    public @NotNull List<Player> viewersOf(@NotNull Player center, boolean shared) {
        List<Player> viewers = new ArrayList<>();
        if (wants(center, PlayerPreference.PARTICLES)) {
            viewers.add(center);
        }
        if (shared) {
            Location location = center.getLocation();
            for (Player other : center.getWorld().getPlayers()) {
                if (!other.equals(center) && other.canSee(center) && wants(other, PlayerPreference.PARTICLES)
                        && other.getLocation().distanceSquared(location) <= VIEW_DISTANCE * VIEW_DISTANCE) {
                    viewers.add(other);
                }
            }
        }
        return viewers;
    }

    /**
     * Shows particles.
     *
     * @param viewers   who sees them
     * @param cue       the particles
     * @param location  where they appear
     * @param tierColor colour of the rank, used by particles without a fixed colour
     */
    public void spawn(@NotNull Collection<Player> viewers, @NotNull ParticleCue cue, @NotNull Location location,
                      @NotNull TextColor tierColor) {
        ParticleEffect effect = config.current().particles().get(cue);
        if (effect == null || effect.count() == 0 || viewers.isEmpty()) {
            return;
        }
        Object data = effect.dataFor(tierColor);
        for (Player viewer : viewers) {
            viewer.spawnParticle(effect.type(), location, effect.count(), effect.spread(), effect.spread(),
                    effect.spread(), effect.speed(), data);
        }
    }

    /**
     * Checks a personal setting. Until a player's data is loaded everything counts as switched on.
     *
     * @param player     the player
     * @param preference the setting
     * @return {@code true} if it is switched on
     */
    public boolean wants(@NotNull Player player, @NotNull PlayerPreference preference) {
        return profiles.of(player).map(profile -> profile.wants(preference)).orElse(true);
    }
}
