package dev.tieredsmp.config.settings;

import dev.tieredsmp.bonus.BonusTable;
import dev.tieredsmp.config.SectionReader;
import dev.tieredsmp.effect.ParticleCue;
import dev.tieredsmp.effect.ParticleEffect;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.effect.SoundEffect;
import dev.tieredsmp.message.Message;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;

/**
 * The complete configuration, checked and converted into Java types.
 *
 * <p>An instance never changes. A reload creates a new one and swaps it in at once, so no part of the plugin can ever
 * see a half-loaded configuration.
 *
 * @param general      general options
 * @param storage      database options
 * @param permissions  permission names
 * @param ranks        ranks and tiers
 * @param bonuses      bonus values
 * @param bonusTable   the bonuses of every special rank, calculated from {@code bonuses}
 * @param swap         rank swapping
 * @param inventory    extra inventory
 * @param playtime     playtime tracking
 * @param animation    slot machine
 * @param display      tab list, name tags and chat
 * @param integrations other plugins and services
 * @param gui          menus
 * @param sounds       sound effects
 * @param particles    particle effects
 * @param messages     texts
 * @param commandHelp  one help text per command
 */
public record PluginConfig(@NotNull GeneralSettings general, @NotNull StorageSettings storage,
                           @NotNull PermissionNodes permissions, @NotNull RankSettings ranks,
                           @NotNull BonusSettings bonuses, @NotNull BonusTable bonusTable, @NotNull SwapSettings swap,
                           @NotNull InventorySettings inventory, @NotNull PlaytimeSettings playtime,
                           @NotNull AnimationSettings animation, @NotNull DisplaySettings display,
                           @NotNull IntegrationSettings integrations, @NotNull GuiSettings gui,
                           @NotNull Map<SoundCue, SoundEffect> sounds,
                           @NotNull Map<ParticleCue, ParticleEffect> particles,
                           @NotNull Map<Message, List<String>> messages,
                           @NotNull Map<String, String> commandHelp) {

    /**
     * Converts a config file.
     *
     * @param user     the file edited by the admin
     * @param bundled  the default file inside the jar
     * @param problems receives one readable line for every invalid value
     * @return the configuration, always complete
     */
    public static @NotNull PluginConfig read(@NotNull ConfigurationSection user, @NotNull ConfigurationSection bundled,
                                             @NotNull List<String> problems) {
        SectionReader in = new SectionReader(user, bundled, problems);
        RankSettings ranks = RankSettings.read(in.section("ranks"));
        BonusSettings bonuses = BonusSettings.read(in.section("bonuses"));

        Map<SoundCue, SoundEffect> sounds = new EnumMap<>(SoundCue.class);
        SectionReader soundSection = in.section("sounds");
        for (SoundCue cue : SoundCue.values()) {
            sounds.put(cue, SoundEffect.read(soundSection, cue.configKey()));
        }
        Map<ParticleCue, ParticleEffect> particles = new EnumMap<>(ParticleCue.class);
        SectionReader particleSection = in.section("particles");
        for (ParticleCue cue : ParticleCue.values()) {
            particles.put(cue, ParticleEffect.read(particleSection.section(cue.configKey())));
        }

        return new PluginConfig(
                GeneralSettings.read(in.section("general")),
                StorageSettings.read(in.section("storage")),
                PermissionNodes.read(in.section("permissions")),
                ranks,
                bonuses,
                new BonusTable(bonuses, ranks.specialRanks()),
                SwapSettings.read(in.section("rank-swap")),
                InventorySettings.read(in.section("extra-inventory")),
                PlaytimeSettings.read(in.section("playtime")),
                AnimationSettings.read(in.section("animation")),
                DisplaySettings.read(in.section("display")),
                IntegrationSettings.read(in.section("integrations")),
                GuiSettings.read(in.section("gui")),
                Map.copyOf(sounds),
                Map.copyOf(particles),
                readMessages(in.section("messages")),
                readCommandHelp(in.section("command-help")));
    }

    private static Map<Message, List<String>> readMessages(SectionReader in) {
        Map<Message, List<String>> messages = new EnumMap<>(Message.class);
        for (Message message : Message.values()) {
            int dot = message.path().indexOf('.');
            messages.put(message, dot < 0 ? in.lines(message.path())
                    : in.section(message.path().substring(0, dot)).lines(message.path().substring(dot + 1)));
        }
        return Map.copyOf(messages);
    }

    private static Map<String, String> readCommandHelp(SectionReader in) {
        Map<String, String> help = new HashMap<>();
        for (String command : in.allKeys()) {
            help.put(command, in.text(command));
        }
        return Map.copyOf(help);
    }

    /**
     * Returns a text.
     *
     * @param message the message
     * @return its lines in MiniMessage format
     */
    public @NotNull List<String> message(@NotNull Message message) {
        return messages.getOrDefault(message, List.of());
    }
}
