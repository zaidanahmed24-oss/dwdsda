package dev.tieredsmp.effect;

import dev.tieredsmp.config.SectionReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.jetbrains.annotations.NotNull;

/**
 * One or more sounds that are played together or as a short melody.
 *
 * @param notes the sounds, each with its own delay
 */
public record SoundEffect(@NotNull List<Note> notes) {

    /** An effect that plays nothing. */
    public static final SoundEffect SILENT = new SoundEffect(List.of());

    /**
     * A single sound.
     *
     * @param key        name of the sound
     * @param volume     volume, 1.0 is normal
     * @param pitch      pitch from 0.5 to 2.0, 1.0 is normal
     * @param delayTicks ticks to wait before the sound is played
     */
    public record Note(@NotNull Key key, float volume, float pitch, int delayTicks) {

        /**
         * Creates the sound that is sent to the player.
         *
         * @param pitchFactor factor for the pitch, 1.0 keeps the configured pitch
         * @return the sound
         */
        public @NotNull Sound toSound(float pitchFactor) {
            return Sound.sound(key, Sound.Source.MASTER, volume, Math.clamp(pitch * pitchFactor, 0.5f, 2.0f));
        }
    }

    /**
     * Reads an effect from the config.
     *
     * @param in  the section
     * @param key name of the value, one line or a list of lines
     * @return the effect without the lines that are not valid
     */
    public static @NotNull SoundEffect read(@NotNull SectionReader in, @NotNull String key) {
        List<Note> notes = new ArrayList<>();
        for (String line : in.lines(key)) {
            if (line.isBlank()) {
                continue;
            }
            Optional<Note> note = parse(line);
            if (note.isEmpty()) {
                in.report(key, line, "\"sound volume pitch +delay\"");
            } else if (!isKnown(note.get().key())) {
                in.report(key, line, "the name of an existing sound");
            } else {
                notes.add(note.get());
            }
        }
        return new SoundEffect(List.copyOf(notes));
    }

    /**
     * Reads one line such as {@code "minecraft:block.note_block.pling 1.0 1.5 +4"}.
     *
     * @param line the text from the config
     * @return the sound, or empty if the text cannot be understood
     */
    public static @NotNull Optional<Note> parse(@NotNull String line) {
        String[] parts = line.trim().split("\\s+");
        try {
            float volume = 1.0f;
            float pitch = 1.0f;
            int delay = 0;
            int numbers = 0;
            for (int i = 1; i < parts.length; i++) {
                if (parts[i].startsWith("+")) {
                    delay = Integer.parseInt(parts[i].substring(1));
                } else if (numbers++ == 0) {
                    volume = Float.parseFloat(parts[i]);
                } else {
                    pitch = Float.parseFloat(parts[i]);
                }
            }
            if (parts[0].isEmpty() || numbers > 2 || delay < 0 || !(volume >= 0) || !(pitch > 0)) {
                return Optional.empty();
            }
            return Optional.of(new Note(Key.key(parts[0]), volume, pitch, delay));
        } catch (NumberFormatException | InvalidKeyException invalid) {
            return Optional.empty();
        }
    }

    /** Sounds of resource packs are not known to the server, so only Minecraft's own sounds can be checked. */
    private static boolean isKnown(Key key) {
        return !key.namespace().equals(Key.MINECRAFT_NAMESPACE)
                || Registry.SOUND_EVENT.get(new NamespacedKey(key.namespace(), key.value())) != null;
    }
}
