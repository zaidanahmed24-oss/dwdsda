package dev.tieredsmp.config.settings;

import dev.tieredsmp.animation.machine.LightPattern;
import dev.tieredsmp.animation.machine.Mood;
import dev.tieredsmp.config.SectionReader;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.DyeColor;
import org.jetbrains.annotations.NotNull;

/**
 * The {@code animation} section.
 *
 * @param enabled              whether ranks are dealt with the slot machine
 * @param screen               where the reels are shown
 * @param speed                speed factor, 1.0 is normal
 * @param onClose              what happens when a player closes the machine early
 * @param protectPlayers       whether players take no damage while their machine runs
 * @param liveTitle            whether the menu title shows the stopped reels
 * @param sharedParticlesLimit with more machines than this, particles are only sent to their own player
 * @param leverEnabled         whether players pull the lever themselves
 * @param autoPullSeconds      time after which the lever pulls itself
 * @param timing               lengths of the parts of the animation
 * @param bossBar              look of the boss bar
 * @param reels                colours of the numbers
 * @param lights               marquee lights for each mood
 * @param summarySize          number of ranks listed in chat at the end
 */
public record AnimationSettings(boolean enabled, @NotNull Screen screen, double speed, @NotNull OnClose onClose,
                                boolean protectPlayers, boolean liveTitle, int sharedParticlesLimit,
                                boolean leverEnabled, int autoPullSeconds, @NotNull Timing timing,
                                @NotNull BossBarLook bossBar, @NotNull ReelLook reels,
                                @NotNull Map<Mood, LightShow> lights, int summarySize) {

    /** Where the reels are shown. */
    public enum Screen {
        /** A menu that looks like a slot machine. */
        GUI,
        /** Titles in the middle of the screen. */
        HUD
    }

    /** What happens when a player closes the machine early. */
    public enum OnClose {
        /** The reels continue in the title. */
        HUD,
        /** The menu opens again. */
        REOPEN
    }

    /**
     * Lengths in ticks at normal speed.
     *
     * @param intro     titles and countdown before the machine opens
     * @param powerOn   lights turning on
     * @param firstReel time until the first reel stops
     * @param nextReel  time between two reels
     * @param suspense  extra time while the next reel decides between a special and a normal rank
     * @param winScreen how long the winning screen stays open
     * @param result    how long the result title stays
     */
    public record Timing(int intro, int powerOn, int firstReel, int nextReel, int suspense, int winScreen,
                         int result) {
    }

    /**
     * Look of the boss bar.
     *
     * @param enabled whether there is a boss bar
     * @param style   how the bar is divided
     * @param intro   colour during the intro
     * @param moods   colour for each mood
     * @param finale  colour at the end
     */
    public record BossBarLook(boolean enabled, @NotNull BossBar.Overlay style, @NotNull BossBar.Color intro,
                              @NotNull Map<Mood, BossBar.Color> moods, @NotNull BossBar.Color finale) {
    }

    /**
     * Two dye colours of a number on a reel.
     *
     * @param digit      colour of the number
     * @param background colour behind the number
     */
    public record DigitLook(@NotNull DyeColor digit, @NotNull DyeColor background) {

        static DigitLook read(SectionReader in) {
            return new DigitLook(in.constant("digit", DyeColor.class), in.constant("background", DyeColor.class));
        }
    }

    /**
     * Colours of the numbers in every situation.
     *
     * @param spinning    number on the winning line while the reel slows down
     * @param blurred     numbers while the reel is fast
     * @param neighbours  numbers above and below the winning line
     * @param stopped     stopped reel
     * @param stoppedHot  stopped reel when a special rank is certain
     * @param stoppedCold stopped reel when no special rank is possible
     */
    public record ReelLook(@NotNull DigitLook spinning, @NotNull DigitLook blurred, @NotNull DigitLook neighbours,
                           @NotNull DigitLook stopped, @NotNull DigitLook stoppedHot,
                           @NotNull DigitLook stoppedCold) {
    }

    /**
     * Marquee lights.
     *
     * @param pattern the movement
     * @param colors  the palette, never empty
     * @param ticks   ticks per step
     */
    public record LightShow(@NotNull LightPattern pattern, @NotNull List<DyeColor> colors, int ticks) {
    }

    static AnimationSettings read(SectionReader in) {
        SectionReader lever = in.section("lever");
        return new AnimationSettings(in.flag("enabled"), in.constant("screen", Screen.class),
                in.decimal("speed", 0.1, 10.0), in.constant("on-close", OnClose.class), in.flag("protect-players"),
                in.flag("live-title"), in.integer("shared-particles-limit", 0, 10_000), lever.flag("enabled"),
                lever.integer("auto-pull-seconds", 1, 60), readTiming(in.section("timing")),
                readBossBar(in.section("boss-bar")), readReels(in.section("reels")), readLights(in.section("lights")),
                in.integer("summary-size", 0, 100));
    }

    private static Timing readTiming(SectionReader in) {
        return new Timing(in.integer("intro", 0, 1200), in.integer("power-on", 0, 1200),
                in.integer("first-reel", 10, 1200), in.integer("next-reel", 5, 1200),
                in.integer("suspense", 0, 1200), in.integer("win-screen", 0, 1200), in.integer("result", 20, 1200));
    }

    private static BossBarLook readBossBar(SectionReader in) {
        Map<Mood, BossBar.Color> moods = new EnumMap<>(Mood.class);
        BossBar.Color intro = in.constant("intro-color", BossBar.Color.class);
        moods.put(Mood.WAITING, intro);
        for (Mood mood : List.of(Mood.SPINNING, Mood.SUSPENSE, Mood.HOT, Mood.COLD)) {
            moods.put(mood, in.constant(nameOf(mood) + "-color", BossBar.Color.class));
        }
        return new BossBarLook(in.flag("enabled"), in.constant("style", BossBar.Overlay.class), intro,
                Map.copyOf(moods), in.constant("finale-color", BossBar.Color.class));
    }

    private static ReelLook readReels(SectionReader in) {
        return new ReelLook(DigitLook.read(in.section("spinning")), DigitLook.read(in.section("blurred")),
                DigitLook.read(in.section("neighbours")), DigitLook.read(in.section("stopped")),
                DigitLook.read(in.section("stopped-hot")), DigitLook.read(in.section("stopped-cold")));
    }

    private static Map<Mood, LightShow> readLights(SectionReader in) {
        Map<Mood, LightShow> lights = new EnumMap<>(Mood.class);
        for (Mood mood : Mood.values()) {
            SectionReader show = in.section(nameOf(mood));
            List<DyeColor> colors = show.constants("colors", DyeColor.class);
            lights.put(mood, new LightShow(show.constant("pattern", LightPattern.class),
                    colors.isEmpty() ? List.of(DyeColor.WHITE) : colors, show.integer("ticks", 1, 200)));
        }
        return Map.copyOf(lights);
    }

    private static String nameOf(Mood mood) {
        return mood.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Converts a length from the config to the configured speed.
     *
     * @param ticks the length at normal speed
     * @return the real length, at least one tick unless the length is zero
     */
    public int scaled(int ticks) {
        return ticks <= 0 ? 0 : Math.max(1, (int) Math.round(ticks / speed));
    }
}
