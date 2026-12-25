package dev.tieredsmp.effect;

import dev.tieredsmp.config.SectionReader;
import java.util.Locale;
import java.util.Set;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A configured burst of particles.
 *
 * @param type   the particle
 * @param count  number of particles, 0 switches the effect off
 * @param spread distance in blocks in which the particles appear
 * @param speed  speed of the particles
 * @param color  fixed colour, or {@code null} to use the colour of the rank
 * @param size   size of dust particles
 */
public record ParticleEffect(@NotNull Particle type, int count, double spread, double speed, @Nullable TextColor color,
                             float size) {

    /** Kinds of extra data this plugin can provide. Particles that need anything else cannot be used. */
    private static final Set<Class<?>> SUPPORTED_DATA =
            Set.of(Void.class, Particle.DustOptions.class, Color.class, Float.class, Integer.class);

    private static final String TIER_COLOR = "tier";

    /**
     * Reads an effect from the config.
     *
     * @param in the section of the effect
     * @return the effect
     */
    public static @NotNull ParticleEffect read(@NotNull SectionReader in) {
        Particle type = in.constant("type", Particle.class);
        int count = in.integer("count", 0, 1_000);
        if (!SUPPORTED_DATA.contains(type.getDataType())) {
            in.report("type", type, "a particle that needs no extra data, for example END_ROD or DUST");
            count = 0;
        }
        TextColor color = NamedTextColor.WHITE;
        if (in.has("color")) {
            color = in.text("color").toLowerCase(Locale.ROOT).equals(TIER_COLOR) ? null : in.color("color");
        }
        return new ParticleEffect(type, count, in.decimal("spread", 0, 32), in.decimal("speed", 0, 32), color,
                in.has("size") ? (float) in.decimal("size", 0.01, 4.0) : 1.0f);
    }

    /**
     * Creates the extra data that some particles need.
     *
     * @param tierColor colour of the rank, used when no fixed colour is configured
     * @return the data, or {@code null} if the particle needs none
     */
    public @Nullable Object dataFor(@NotNull TextColor tierColor) {
        Class<?> dataType = type.getDataType();
        if (dataType == Void.class) {
            return null;
        }
        Color bukkitColor = Color.fromRGB((color == null ? tierColor : color).value());
        if (dataType == Particle.DustOptions.class) {
            return new Particle.DustOptions(bukkitColor, size);
        }
        if (dataType == Color.class) {
            return bukkitColor;
        }
        return dataType == Float.class ? (Object) 1.0f : (Object) 0;
    }
}
