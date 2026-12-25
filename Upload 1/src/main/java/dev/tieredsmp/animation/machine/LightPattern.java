package dev.tieredsmp.animation.machine;

/**
 * Movements of the marquee lights around the slot machine.
 *
 * <p>Every pattern is a pure function: for a light and a point in time it returns which colour of the palette the
 * light has. That keeps the lights free of any state that would have to be stored per player.
 */
public enum LightPattern {

    /** All colours run around the machine one after another. */
    CHASE {
        @Override
        public int colorIndex(int light, int lights, long step, int colors) {
            return Math.floorMod(light - step, colors);
        }
    },

    /** Two bright heads with fading tails run around the machine. The last colour is the background. */
    COMET {
        @Override
        public int colorIndex(int light, int lights, long step, int colors) {
            int half = Math.max(1, lights / 2);
            int distance = Math.floorMod(step - light, half);
            return Math.min(distance, colors - 1);
        }
    },

    /** The whole marquee flashes, with neighbouring lights in turn. */
    STROBE {
        @Override
        public int colorIndex(int light, int lights, long step, int colors) {
            return Math.floorMod(step + light % 2, colors);
        }
    },

    /** Every light changes at random. */
    SPARKLE {
        @Override
        public int colorIndex(int light, int lights, long step, int colors) {
            // A small integer hash gives the same "random" colour for the same light and step.
            long hash = (step * 0x9E3779B97F4A7C15L) ^ (light * 0xC2B2AE3D27D4EB4FL);
            hash ^= hash >>> 29;
            hash *= 0xBF58476D1CE4E5B9L;
            return Math.floorMod(hash >>> 32, colors);
        }
    };

    /**
     * Picks the colour of a light.
     *
     * @param light  position of the light, counted clockwise
     * @param lights total number of lights
     * @param step   number of steps since the pattern started
     * @param colors number of colours in the palette
     * @return an index from 0 to {@code colors - 1}
     */
    public abstract int colorIndex(int light, int lights, long step, int colors);
}
