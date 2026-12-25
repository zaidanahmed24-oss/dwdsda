package dev.tieredsmp.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.jetbrains.annotations.NotNull;

/** Formats numbers for players. */
public final class Numbers {

    private Numbers() {
    }

    /**
     * Writes a number without unnecessary zeros: 10.5, 15.38, 20.
     *
     * @param value the number
     * @return the text with at most two decimals
     */
    public static @NotNull String trim(double value) {
        BigDecimal rounded = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        return rounded.toPlainString();
    }

    /**
     * Counts the digits of a positive number.
     *
     * @param value the number
     * @return for example 4 for 1000
     */
    public static int digits(int value) {
        return Integer.toString(value).length();
    }
}
