package com.thewinterframework.number;

import java.text.DecimalFormat;
import org.jetbrains.annotations.NotNull;

/** Utility methods for numbers. */
public class NumberUtils {
    private static final int ABBREVIATION_BASE = 1000;
    private static final String ABBREVIATION_SUFFIXES = "kMBTPE";

    /**
     * Format a number with a specific number of decimals.
     *
     * @param number The number to format.
     * @param decimals The number of decimals to format the number with.
     * @return The formatted number.
     */
    public static @NotNull String formatNumber(final double number, final int decimals) {
        final var pattern = new StringBuilder("0");
        if (decimals > 0) {
            pattern.append(".");
            pattern.append("0".repeat(decimals));
        }
        final var decimalFormat = new DecimalFormat(pattern.toString());
        return decimalFormat.format(number);
    }

    /**
     * Abbreviate a number to a more readable format. For example, 1000 becomes 1k.
     *
     * @param number The number to abbreviate.
     * @return The abbreviated number.
     */
    public static @NotNull String abbreviateNumber(final long number) {
        if (number < ABBREVIATION_BASE) {
            return String.valueOf(number);
        }
        final var exp = (int) (Math.log(number) / Math.log(ABBREVIATION_BASE));
        final var suffix = ABBREVIATION_SUFFIXES.charAt(exp - 1);
        return String.format("%.1f%c", number / Math.pow(ABBREVIATION_BASE, exp), suffix);
    }
}
