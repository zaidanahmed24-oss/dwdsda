package dev.tieredsmp.effect;

import java.util.Collection;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Moving particle shapes. Every method draws a single step, so the caller decides how fast a shape moves. */
public final class ParticleShapes {

    private static final int HELIX_STEPS_PER_PASS = 40;
    private static final double HELIX_HEIGHT = 2.2;
    private static final double HELIX_RADIUS = 0.9;
    private static final double HELIX_TURN = 0.38;

    private final EffectPlayer effects;

    /**
     * Creates the shapes.
     *
     * @param effects shows the particles
     */
    public ParticleShapes(@NotNull EffectPlayer effects) {
        this.effects = effects;
    }

    /**
     * Draws a ring on the ground around a player.
     *
     * @param viewers who sees it
     * @param cue     the particles
     * @param center  position of the player's feet
     * @param radius  size of the ring in blocks
     * @param points  number of points on the ring
     * @param turn    rotation of the ring in radians
     * @param color   colour of the rank
     */
    public void ring(@NotNull Collection<Player> viewers, @NotNull ParticleCue cue, @NotNull Location center,
                     double radius, int points, double turn, @NotNull TextColor color) {
        for (int i = 0; i < points; i++) {
            double angle = turn + 2.0 * Math.PI * i / points;
            effects.spawn(viewers, cue, center.clone().add(Math.cos(angle) * radius, 0.1, Math.sin(angle) * radius),
                    color);
        }
    }

    /**
     * Draws one step of two strands that wind up around a player.
     *
     * @param viewers who sees it
     * @param cue     the particles
     * @param center  position of the player's feet
     * @param step    number of the step, counting up
     * @param color   colour of the rank
     */
    public void helix(@NotNull Collection<Player> viewers, @NotNull ParticleCue cue, @NotNull Location center,
                      int step, @NotNull TextColor color) {
        double height = step % HELIX_STEPS_PER_PASS / (double) HELIX_STEPS_PER_PASS * HELIX_HEIGHT;
        double angle = step * HELIX_TURN;
        for (int strand = 0; strand < 2; strand++) {
            double turned = angle + strand * Math.PI;
            effects.spawn(viewers, cue, center.clone().add(Math.cos(turned) * HELIX_RADIUS, height,
                    Math.sin(turned) * HELIX_RADIUS), color);
        }
    }
}
