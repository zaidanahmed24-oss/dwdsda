package dev.tieredsmp.animation;

import dev.tieredsmp.effect.EffectPlayer;
import dev.tieredsmp.effect.ParticleCue;
import dev.tieredsmp.effect.ParticleShapes;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.effect.SoundEffect;
import dev.tieredsmp.player.PlayerPreference;
import java.time.Duration;
import java.util.List;
import java.util.random.RandomGenerator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * A short title animation: random numbers race through the title and stop on the new rank. It is shown after rank swaps
 * and instead of the slot machine when that is switched off.
 */
public final class RankTitleAnimation implements PlayerAnimation {

    private static final int ROLL_TICKS = 24;
    private static final int ROLL_FRAME_TICKS = 2;
    private static final int HOLD_TICKS = 50;
    private static final Duration FRAME_STAY = Duration.ofMillis(500);

    private final Player player;
    private final EffectPlayer effects;
    private final ParticleShapes shapes;
    private final Content content;
    private final boolean showTitles;
    private int tick;
    private List<Player> viewers = List.of();

    /**
     * What the title shows.
     *
     * @param rank      the formatted new rank
     * @param subtitle  the text below it
     * @param color     colour of the new rank
     * @param maxRank   highest number that appears while rolling
     * @param sounds    played when the numbers stop
     * @param burst     particles shown when the numbers stop
     * @param withHelix whether two strands of light wind up around the player afterwards
     */
    public record Content(@NotNull Component rank, @NotNull Component subtitle, @NotNull TextColor color, int maxRank,
                          @NotNull SoundEffect sounds, @NotNull ParticleCue burst, boolean withHelix) {
    }

    /**
     * Creates the animation.
     *
     * @param player  who sees it
     * @param effects plays sounds and particles
     * @param content what the title shows
     */
    public RankTitleAnimation(@NotNull Player player, @NotNull EffectPlayer effects, @NotNull Content content) {
        this.player = player;
        this.effects = effects;
        this.shapes = new ParticleShapes(effects);
        this.content = content;
        this.showTitles = effects.wants(player, PlayerPreference.TITLES);
    }

    @Override
    public @NotNull Player player() {
        return player;
    }

    @Override
    public boolean tick() {
        if (tick < ROLL_TICKS) {
            if (tick % ROLL_FRAME_TICKS == 0) {
                int number = RandomGenerator.getDefault().nextInt(1, content.maxRank() + 1);
                show(Component.text("#" + number, NamedTextColor.GRAY, TextDecoration.BOLD), FRAME_STAY);
                effects.play(player, SoundCue.REEL_TICK, 0.8f + (float) tick / ROLL_TICKS);
            }
        } else if (tick == ROLL_TICKS) {
            showResult();
        } else if (content.withHelix()) {
            shapes.helix(viewers, ParticleCue.RANK_STOLEN_HELIX, player.getLocation(), tick, content.color());
        }
        return ++tick < ROLL_TICKS + HOLD_TICKS;
    }

    @Override
    public void finishNow() {
        // Titles disappear by themselves and the rank was already changed before the animation started.
    }

    private void showResult() {
        show(content.rank(), Duration.ofMillis(HOLD_TICKS * 50L));
        effects.play(player, content.sounds(), 1.0f);
        viewers = effects.viewersOf(player, true);
        effects.spawn(viewers, content.burst(), player.getLocation().add(0.0, 1.0, 0.0), content.color());
    }

    private void show(Component title, Duration stay) {
        if (showTitles) {
            player.showTitle(Title.title(title, content.subtitle(),
                    Title.Times.times(Duration.ZERO, stay, Duration.ofMillis(500))));
        }
    }
}
