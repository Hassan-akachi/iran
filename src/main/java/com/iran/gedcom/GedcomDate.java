package com.iran.gedcom;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * GEDCOM dates: "12 MAR 1950", "MAR 1950", "1950", "ABT 1950", "BEF 1950", "BET 1940 AND 1950"...
 *
 * Ìran stores real dates only (they drive birthdays and reminders), so only an exact day becomes a
 * LocalDate. Anything vaguer is kept as text so it isn't lost (it goes into the life story) and
 * isn't invented ("1950" must not become 1 January 1950, or the app would remind everyone that day).
 */
public final class GedcomDate {

    static final List<String> MONTHS =
            List.of("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC");

    private GedcomDate() {}

    /** An exact day, or null if the value is partial, approximate, a range or nonsense. */
    public static LocalDate exact(String value) {
        if (value == null) return null;
        String[] parts = value.trim().toUpperCase(Locale.ROOT).split("\\s+");
        if (parts.length != 3) return null;
        try {
            int day = Integer.parseInt(parts[0]);
            int month = MONTHS.indexOf(parts[1]) + 1;
            int year = Integer.parseInt(parts[2]);
            if (month == 0 || year < 1000 || year > 9999) return null;
            return LocalDate.of(year, month, day);
        } catch (NumberFormatException | DateTimeException e) {
            return null; // "31 FEB 1950", "@#DJULIAN@ ..." etc.
        }
    }

    /** "12 MAR 1950". */
    public static String format(LocalDate d) {
        return d.getDayOfMonth() + " " + MONTHS.get(d.getMonthValue() - 1) + " " + d.getYear();
    }

    /** A readable version of a vague date for the life story: "ABT 1950" → "about 1950". */
    public static String describe(String value) {
        String v = value.trim();
        String upper = v.toUpperCase(Locale.ROOT);
        for (String[] w : new String[][] {{"ABT ", "about "}, {"EST ", "about "}, {"CAL ", "about "},
                {"BEF ", "before "}, {"AFT ", "after "}, {"BET ", "between "}, {"FROM ", "from "}}) {
            if (upper.startsWith(w[0])) return w[1] + v.substring(w[0].length()).replaceAll("(?i) AND ", " and ").replaceAll("(?i) TO ", " to ");
        }
        return v;
    }
}
