package dev.tieredsmp.animation.machine;

import dev.tieredsmp.config.settings.AnimationSettings;
import dev.tieredsmp.config.settings.AnimationSettings.DigitLook;
import dev.tieredsmp.effect.EffectPlayer;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerPreference;
import java.time.Duration;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.DyeColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Boss bar, action bar and titles of one slot machine. Players who switched them off see nothing here. */
final class MachineHud {

    private static final Duration FRAME_STAY = Duration.ofMillis(900);
    private static final Duration FRAME_FADE = Duration.ofMillis(200);

    private final Player player;
    private final MessageService messages;
    private final AnimationSettings settings;
    private final boolean showBars;
    private final boolean showTitles;
    private final BossBar bossBar;
    private boolean barVisible;

    /**
     * Creates the display. Nothing is visible yet.
     *
     * @param player   the viewer
     * @param settings the animation settings
     * @param messages formats texts
     * @param effects  knows the viewer's personal settings
     */
    MachineHud(@NotNull Player player, @NotNull AnimationSettings settings, @NotNull MessageService messages,
               @NotNull EffectPlayer effects) {
        this.player = player;
        this.settings = settings;
        this.messages = messages;
        this.showBars = effects.wants(player, PlayerPreference.BARS);
        this.showTitles = effects.wants(player, PlayerPreference.TITLES);
        this.bossBar = BossBar.bossBar(Component.empty(), 0.0f, settings.bossBar().intro(),
                settings.bossBar().style());
    }

    /**
     * Changes text and colour of the boss bar and shows it if necessary.
     *
     * @param color   the colour
     * @param message the text
     * @param tags    values for the placeholders in the text
     */
    void bar(@NotNull BossBar.Color color, @NotNull Message message, @NotNull TagResolver... tags) {
        if (!showBars || !settings.bossBar().enabled()) {
            return;
        }
        bossBar.color(color);
        bossBar.name(messages.get(message, tags));
        if (!barVisible) {
            barVisible = true;
            player.showBossBar(bossBar);
        }
    }

    /**
     * Fills the boss bar.
     *
     * @param progress from 0 to 1
     */
    void barProgress(double progress) {
        bossBar.progress((float) Math.clamp(progress, 0.0, 1.0));
    }

    /**
     * Shows a text above the hotbar.
     *
     * @param message the text
     * @param tags    values for the placeholders in the text
     */
    void actionBar(@NotNull Message message, @NotNull TagResolver... tags) {
        if (showBars) {
            player.sendActionBar(messages.get(message, tags));
        }
    }

    /**
     * Shows a title that is replaced by the next frame shortly after.
     *
     * @param title    the big text
     * @param subtitle the small text
     */
    void frame(@NotNull Component title, @NotNull Component subtitle) {
        if (showTitles) {
            player.showTitle(Title.title(title, subtitle, Title.Times.times(Duration.ZERO, FRAME_STAY, FRAME_FADE)));
        }
    }

    /**
     * Shows a title that stays for a while.
     *
     * @param title    the big text
     * @param subtitle the small text
     * @param stay     how long it stays
     */
    void title(@NotNull Component title, @NotNull Component subtitle, @NotNull Duration stay) {
        if (showTitles) {
            player.showTitle(Title.title(title, subtitle,
                    Title.Times.times(Duration.ofMillis(150), stay, Duration.ofMillis(700))));
        }
    }

    /**
     * Writes the reels as a title: stopped digits bright, spinning digits pale.
     *
     * @param machine the spin
     * @param tick    ticks since the lever was pulled
     * @return the text
     */
    @NotNull Component reelsAsTitle(@NotNull SlotMachine machine, int tick) {
        AnimationSettings.ReelLook looks = settings.reels();
        TextComponent.Builder text = Component.text();
        for (int index = 0; index < machine.reelCount(); index++) {
            Reel reel = machine.reel(index);
            boolean stopped = reel.isStoppedAt(tick);
            TextColor color = stopped ? colorOf(stoppedLook(looks, machine.mood(index + 1)).background())
                    : colorOf(looks.spinning().digit());
            text.append(Component.text(reel.digitAt(tick), color).decoration(TextDecoration.BOLD, stopped));
            if (index < machine.reelCount() - 1) {
                text.append(Component.text(" "));
            }
        }
        return text.build();
    }

    private static DigitLook stoppedLook(AnimationSettings.ReelLook looks, Mood mood) {
        return switch (mood) {
            case HOT -> looks.stoppedHot();
            case COLD -> looks.stoppedCold();
            case WAITING, SPINNING, SUSPENSE -> looks.stopped();
        };
    }

    private static TextColor colorOf(DyeColor dye) {
        return TextColor.color(dye.getColor().asRGB());
    }

    /**
     * Writes the stopped digits as plain text for the title of the menu, for example {@code 0 0 ? ?}.
     *
     * @param machine the spin
     * @param tick    ticks since the lever was pulled
     * @return the placeholder {@code <reels>}
     */
    static @NotNull TagResolver reelsTag(@NotNull SlotMachine machine, int tick) {
        StringBuilder text = new StringBuilder();
        for (int index = 0; index < machine.reelCount(); index++) {
            Reel reel = machine.reel(index);
            text.append(index == 0 ? "" : " ").append(reel.isStoppedAt(tick) ? reel.digitAt(tick) : "?");
        }
        return Tags.text("reels", text);
    }

    /** Removes the boss bar. */
    void hide() {
        if (barVisible) {
            barVisible = false;
            player.hideBossBar(bossBar);
        }
    }
}
