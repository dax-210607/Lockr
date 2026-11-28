package service;

/**
 * Standalone input validation utilities for escrow amounts and identifiers.
 */
public class ValidationHelper {

    private ValidationHelper() {
    }

    public static boolean isPositiveAmount(double amount) {
        return !Double.isNaN(amount) && !Double.isInfinite(amount) && amount > 0.0;
    }

    public static boolean isNonBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public static boolean isValidId(int id) {
        return id > 0;
    }
}
