package service;

import java.util.Locale;

/**
 * Utility helpers for formatting monetary amounts consistently.
 */
public class CurrencyFormatter {

    private CurrencyFormatter() {
    }

    public static String formatUsd(double amount) {
        return String.format(Locale.US, "$%.2f", amount);
    }

    public static String formatPlain(double amount) {
        return String.format(Locale.US, "%.2f", amount);
    }

    public static double roundTwoDecimals(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }
}
