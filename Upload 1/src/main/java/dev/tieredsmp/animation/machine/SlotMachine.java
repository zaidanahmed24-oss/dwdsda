package dev.tieredsmp.animation.machine;

import dev.tieredsmp.config.settings.AnimationSettings;
import dev.tieredsmp.config.settings.RankSettings;
import dev.tieredsmp.util.Numbers;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/**
 * One spin of the slot machine, planned from start to end.
 *
 * <p>Every digit of the rank has its own reel, so rank 12 of 1000 is shown as 0-0-1-2. The reels stop from left to
 * right. With every stop fewer ranks remain possible, which decides the {@link Mood} and how long the next reel is kept
 * spinning. The class only does the maths. Drawing and sounds are up to {@link SlotMachineSession}.
 */
public final class SlotMachine {

    /** Every reel shows a lucky seven before it starts. */
    public static final int IDLE_DIGIT = 7;

    private static final double SLOWEST_REEL = 0.78;
    private static final double SPEED_STEP = 0.07;
    private static final int START_DELAY = 3;
    private static final int EXTRA_BRAKE_TICKS = 14;

    private final int maxRank;
    private final int specialRanks;
    private final int[] digits;
    private final List<Reel> reels;

    /**
     * Plans a spin.
     *
     * @param rank     the rank the machine has to show at the end
     * @param ranks    the number of ranks
     * @param settings lengths and speed of the animation
     */
    public SlotMachine(int rank, @NotNull RankSettings ranks, @NotNull AnimationSettings settings) {
        if (!ranks.isValid(rank)) {
            throw new IllegalArgumentException("Rank " + rank + " does not exist");
        }
        this.maxRank = ranks.maxRank();
        this.specialRanks = ranks.specialRanks();
        this.digits = digitsOf(rank, Numbers.digits(ranks.maxRank()));
        this.reels = plan(settings);
    }

    /**
     * The ranks that are still possible.
     *
     * @param from the best possible rank
     * @param to   the worst possible rank
     */
    public record Range(int from, int to) {
    }

    /**
     * Returns the number of reels.
     *
     * @return one reel per digit of the worst rank
     */
    public int reelCount() {
        return digits.length;
    }

    /**
     * Returns a reel.
     *
     * @param index position from the left, starting at 0
     * @return the reel
     */
    public @NotNull Reel reel(int index) {
        return reels.get(index);
    }

    /**
     * Returns the length of the spin.
     *
     * @return the tick in which the last reel stops
     */
    public int duration() {
        return reels.getLast().stopTick();
    }

    /**
     * Counts the reels that have stopped.
     *
     * @param tick ticks since the lever was pulled
     * @return the number of stopped reels, counted from the left
     */
    public int stoppedReels(int tick) {
        int stopped = 0;
        while (stopped < reels.size() && reels.get(stopped).isStoppedAt(tick)) {
            stopped++;
        }
        return stopped;
    }

    /**
     * Calculates which ranks are still possible.
     *
     * @param stoppedReels the number of reels that show their final digit
     * @return the possible ranks
     */
    public @NotNull Range possibleRanks(int stoppedReels) {
        int known = 0;
        int unknown = 1;
        for (int i = 0; i < digits.length; i++) {
            known = known * 10 + (i < stoppedReels ? digits[i] : 0);
            unknown *= i < stoppedReels ? 1 : 10;
        }
        return new Range(Math.max(1, known), Math.min(maxRank, known + unknown - 1));
    }

    /**
     * Returns how exciting the moment is.
     *
     * @param stoppedReels the number of reels that show their final digit
     * @return the mood
     */
    public @NotNull Mood mood(int stoppedReels) {
        Range range = possibleRanks(stoppedReels);
        if (range.to() <= specialRanks) {
            return Mood.HOT;
        }
        if (range.from() > specialRanks) {
            return Mood.COLD;
        }
        // Right at the start everything is possible. It gets exciting once the special ranks are within reach.
        return range.to() < specialRanks * 10 ? Mood.SUSPENSE : Mood.SPINNING;
    }

    /**
     * Rates the tension for the light bar at the bottom of the machine.
     *
     * @param stoppedReels the number of reels that show their final digit
     * @return a level from 0 (nothing to win any more) to 6 (special rank guaranteed)
     */
    public int tension(int stoppedReels) {
        return switch (mood(stoppedReels)) {
            case WAITING, COLD -> 0;
            case SPINNING -> Math.min(2, 1 + stoppedReels);
            case SUSPENSE -> Math.min(5, 2 + stoppedReels);
            case HOT -> 6;
        };
    }

    private List<Reel> plan(AnimationSettings settings) {
        AnimationSettings.Timing timing = settings.timing();
        List<Reel> planned = new ArrayList<>(digits.length);
        int stop = 0;
        for (int i = 0; i < digits.length; i++) {
            int length = settings.scaled(i == 0 ? timing.firstReel() : timing.nextReel() + extraTime(timing, mood(i)));
            stop += length;
            int start = Math.min(i * START_DELAY, stop - 1);
            int brake = i == 0 ? length * 2 / 3 : length + settings.scaled(EXTRA_BRAKE_TICKS);
            planned.add(new Reel(IDLE_DIGIT, digits[i], start, stop, brake, SLOWEST_REEL + i * SPEED_STEP));
        }
        return List.copyOf(planned);
    }

    private static int extraTime(AnimationSettings.Timing timing, Mood mood) {
        return switch (mood) {
            case SUSPENSE -> timing.suspense();
            case HOT -> timing.suspense() / 2;
            case WAITING, SPINNING, COLD -> 0;
        };
    }

    private static int[] digitsOf(int rank, int count) {
        int[] digits = new int[count];
        int rest = rank;
        for (int i = count - 1; i >= 0; i--) {
            digits[i] = rest % 10;
            rest /= 10;
        }
        return digits;
    }
}
