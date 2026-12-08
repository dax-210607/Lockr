package service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Utility methods for working with contract deadline date ranges.
 */
public class DateRangeHelper {

    private DateRangeHelper() {
    }

    public static long daysBetween(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return 0L;
        }
        return ChronoUnit.DAYS.between(start, end);
    }

    public static boolean isWithinRange(LocalDate target, LocalDate start, LocalDate end) {
        if (target == null || start == null || end == null) {
            return false;
        }
        return !target.isBefore(start) && !target.isAfter(end);
    }
}
