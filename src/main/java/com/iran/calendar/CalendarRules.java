package com.iran.calendar;

import java.time.LocalDate;
import java.time.Month;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure date maths for yearly occurrences (birthdays, anniversaries, remembrance days).
 * Unit-tested in CalendarRulesTest.
 */
public final class CalendarRules {

    /** The longest window one calendar request may ask for. */
    public static final int MAX_RANGE_DAYS = 400;

    private CalendarRules() {}

    /** One yearly occurrence: the date it falls on and how many years it marks. */
    public record Occurrence(LocalDate date, int years) {}

    /**
     * Every anniversary of {@code original} between {@code from} and {@code to} (inclusive).
     * Year 0 (the original day itself) is skipped: a birthday starts at 1.
     * Someone born on 29 February celebrates on 28 February in non-leap years.
     */
    public static List<Occurrence> anniversaries(LocalDate original, LocalDate from, LocalDate to) {
        List<Occurrence> out = new ArrayList<>();
        if (original == null || to.isBefore(from)) return out;
        for (int year = from.getYear(); year <= to.getYear(); year++) {
            int years = year - original.getYear();
            if (years <= 0) continue;
            LocalDate date = onYear(original, year);
            if (!date.isBefore(from) && !date.isAfter(to)) out.add(new Occurrence(date, years));
        }
        return out;
    }

    static LocalDate onYear(LocalDate original, int year) {
        if (original.getMonth() == Month.FEBRUARY && original.getDayOfMonth() == 29 && !java.time.Year.isLeap(year)) {
            return LocalDate.of(year, 2, 28);
        }
        return original.withYear(year);
    }

    /** null when the range is fine, otherwise the problem. */
    public static String validateRange(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) return "'to' must be on or after 'from'";
        if (ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) return "Ask for at most " + MAX_RANGE_DAYS + " days at a time";
        return null;
    }
}
