package dev.tieredsmp.animation.machine;

/**
 * The movement of one reel with the digits 0 to 9.
 *
 * <p>A reel runs at full speed first and then brakes evenly, like a real slot machine. The whole way is calculated in
 * advance: the distance is chosen so that the braking ends exactly on the wanted digit. Nothing has to be corrected at
 * the end, so there is never a visible jump.
 */
public final class Reel {

    private static final int DIGITS = 10;

    /** Hides rounding errors such as a position of 41.9999999 instead of 42. */
    private static final double EPSILON = 1.0e-6;

    private final int firstDigit;
    private final int startTick;
    private final int stopTick;
    private final int brakeTicks;
    private final int distance;
    private final double fullSpeed;

    /**
     * Plans the movement.
     *
     * @param firstDigit  digit on the winning line before the reel starts
     * @param targetDigit digit on the winning line after the reel stopped
     * @param startTick   tick in which the reel starts
     * @param stopTick    tick in which the reel stops, later than {@code startTick}
     * @param brakeTicks  length of the braking phase
     * @param wantedSpeed speed in digits per tick. The real speed differs a little so that the digit fits.
     */
    public Reel(int firstDigit, int targetDigit, int startTick, int stopTick, int brakeTicks, double wantedSpeed) {
        if (stopTick <= startTick) {
            throw new IllegalArgumentException("A reel has to stop after it started");
        }
        int duration = stopTick - startTick;
        this.firstDigit = firstDigit;
        this.startTick = startTick;
        this.stopTick = stopTick;
        this.brakeTicks = Math.clamp(brakeTicks, 0, duration);

        // While braking evenly the reel covers half of the way it would cover at full speed.
        double timeAtFullSpeed = duration - this.brakeTicks / 2.0;
        int offset = Math.floorMod(targetDigit - firstDigit, DIGITS);
        long fullTurns = Math.max(1, Math.round((wantedSpeed * timeAtFullSpeed - offset) / DIGITS));
        this.distance = (int) (fullTurns * DIGITS + offset);
        this.fullSpeed = distance / timeAtFullSpeed;
    }

    /**
     * Returns the digit on the winning line.
     *
     * @param tick the time
     * @return a digit from 0 to 9
     */
    public int digitAt(int tick) {
        return (firstDigit + passedDigits(tick)) % DIGITS;
    }

    /**
     * Counts how many digits have passed the winning line.
     *
     * @param tick the time
     * @return the number of digits since the start
     */
    public int passedDigits(int tick) {
        return (int) Math.floor(positionAt(tick) + EPSILON);
    }

    /**
     * Returns the speed.
     *
     * @param tick the time
     * @return the speed in digits per tick, 0 when the reel does not move
     */
    public double speedAt(int tick) {
        if (tick < startTick || tick >= stopTick) {
            return 0.0;
        }
        int remaining = stopTick - tick;
        return remaining >= brakeTicks ? fullSpeed : fullSpeed * remaining / brakeTicks;
    }

    /**
     * Checks whether the reel has reached its digit.
     *
     * @param tick the time
     * @return {@code true} from the stop on
     */
    public boolean isStoppedAt(int tick) {
        return tick >= stopTick;
    }

    /**
     * Returns the time of the stop.
     *
     * @return the tick
     */
    public int stopTick() {
        return stopTick;
    }

    private double positionAt(int tick) {
        if (tick <= startTick) {
            return 0.0;
        }
        if (tick >= stopTick) {
            return distance;
        }
        int elapsed = tick - startTick;
        int freeTicks = stopTick - startTick - brakeTicks;
        if (elapsed <= freeTicks) {
            return fullSpeed * elapsed;
        }
        double braking = elapsed - freeTicks;
        return fullSpeed * (freeTicks + braking - braking * braking / (2.0 * brakeTicks));
    }
}
