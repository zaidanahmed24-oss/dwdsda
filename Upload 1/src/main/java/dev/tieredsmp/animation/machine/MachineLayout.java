package dev.tieredsmp.animation.machine;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/**
 * Where every part of the slot machine is placed in the six rows of the menu.
 *
 * <pre>
 *   * * * * L * * * *     * marquee light   L logo
 *   * 0 | 0 | 1 | 2 K     0-9 reels         | separator
 *   > 0 | 0 | 1 | 2 K     > winning line    K lever
 *   * 0 | 0 | 1 | 2 K
 *   * * * * * * * * *
 *   P m m m B m m m T     P player  m tension meter  B button  T prizes
 * </pre>
 */
public final class MachineLayout {

    /** Number of slots of the menu. */
    public static final int SIZE = 54;
    /** The logo at the top. */
    public static final int LOGO = 4;
    /** The arrow that marks the winning line. */
    public static final int PAYLINE_ARROW = 18;
    /** The player's head. */
    public static final int PLAYER = 45;
    /** The button that pulls the lever, later the result. */
    public static final int BUTTON = 49;
    /** The list of prizes. */
    public static final int PAYTABLE = 53;
    /** The three slots of the lever from top to bottom. */
    public static final List<Integer> LEVER = List.of(17, 26, 35);
    /** The tension meter from low to high. The two halves grow outwards from the button. */
    public static final List<Integer> METER = List.of(48, 50, 47, 51, 46, 52);
    /** All marquee lights, clockwise from the top left. */
    public static final List<Integer> LIGHTS =
            List.of(0, 1, 2, 3, 5, 6, 7, 8, 44, 43, 42, 41, 40, 39, 38, 37, 36, 27, 9);

    /** Most reels that fit next to each other. */
    public static final int MAX_REELS = 5;

    private static final int COLUMNS = 9;
    private static final int FIRST_REEL_ROW = 1;
    private static final int VISIBLE_ROWS = 3;

    private final List<Integer> reelColumns;
    private final List<Integer> separatorColumns;

    /**
     * Creates the layout.
     *
     * @param reels number of reels, 1 to 5
     */
    public MachineLayout(int reels) {
        this.reelColumns = switch (reels) {
            case 1 -> List.of(4);
            case 2 -> List.of(3, 5);
            case 3 -> List.of(2, 4, 6);
            case 4 -> List.of(1, 3, 5, 7);
            case 5 -> List.of(2, 3, 4, 5, 6);
            default -> throw new IllegalArgumentException("The machine has space for 1 to 5 reels, not " + reels);
        };
        List<Integer> separators = new ArrayList<>();
        for (int column = 1; column < COLUMNS - 1; column++) {
            if (!reelColumns.contains(column)) {
                separators.add(column);
            }
        }
        this.separatorColumns = List.copyOf(separators);
    }

    /**
     * Returns the number of reels.
     *
     * @return 1 to 5
     */
    public int reelCount() {
        return reelColumns.size();
    }

    /**
     * Returns the slot of a digit.
     *
     * @param reel position of the reel from the left
     * @param row  0 above the winning line, 1 on it, 2 below it
     * @return the slot
     */
    public int reelSlot(int reel, int row) {
        return slot(FIRST_REEL_ROW + row, reelColumns.get(reel));
    }

    /**
     * Returns the slot of a part between the reels.
     *
     * @param separator position from the left
     * @param row       0 above the winning line, 1 on it, 2 below it
     * @return the slot
     */
    public int separatorSlot(int separator, int row) {
        return slot(FIRST_REEL_ROW + row, separatorColumns.get(separator));
    }

    /**
     * Returns the number of columns between and beside the reels.
     *
     * @return the number of columns
     */
    public int separatorCount() {
        return separatorColumns.size();
    }

    /**
     * Returns the number of visible digits per reel.
     *
     * @return always 3
     */
    public int visibleRows() {
        return VISIBLE_ROWS;
    }

    /**
     * Checks whether a click on a slot pulls the lever.
     *
     * @param slot the slot
     * @return {@code true} for the lever and the button
     */
    public static boolean isLever(int slot) {
        return slot == BUTTON || LEVER.contains(slot);
    }

    private static int slot(int row, int column) {
        return row * COLUMNS + column;
    }

    /**
     * Lists every slot between and beside the reels.
     *
     * @return the slots of all separators, row by row
     */
    public @NotNull List<Integer> separatorSlots() {
        List<Integer> slots = new ArrayList<>();
        for (int row = 0; row < VISIBLE_ROWS; row++) {
            for (int separator = 0; separator < separatorColumns.size(); separator++) {
                slots.add(separatorSlot(separator, row));
            }
        }
        return slots;
    }
}
