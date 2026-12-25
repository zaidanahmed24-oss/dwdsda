package dev.tieredsmp.animation.machine;

/**
 * How exciting the current moment on the slot machine is.
 *
 * <p>The reels stop from left to right, so with every stopped reel fewer ranks remain possible. The mood follows from
 * those remaining ranks and decides about lights, sounds and how long the next reel keeps spinning.
 */
public enum Mood {

    /** The lever has not been pulled yet. */
    WAITING,

    /** The reels spin and no reel has stopped yet. */
    SPINNING,

    /** Both a special rank and a normal rank are still possible. */
    SUSPENSE,

    /** Every rank that is still possible is a special rank. */
    HOT,

    /** No special rank is possible any more. */
    COLD
}
