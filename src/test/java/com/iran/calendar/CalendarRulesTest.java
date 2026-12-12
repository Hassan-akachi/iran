package com.iran.calendar;

import com.iran.calendar.CalendarRules.Occurrence;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalendarRulesTest {

    @Test
    void birthdaysInsideTheWindowWithAge() {
        List<Occurrence> o = CalendarRules.anniversaries(
                LocalDate.of(1984, 1, 15), LocalDate.of(2026, 12, 12), LocalDate.of(2027, 12, 11));
        assertThat(o).containsExactly(new Occurrence(LocalDate.of(2027, 1, 15), 43));
    }

    @Test
    void windowAcrossTwoYearsCanHoldTwoOccurrences() {
        List<Occurrence> o = CalendarRules.anniversaries(
                LocalDate.of(2000, 6, 1), LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31));
        assertThat(o).extracting(Occurrence::years).containsExactly(26, 27);
    }

    @Test
    void leapDayBirthdaysFallOnFeb28InOtherYears() {
        LocalDate born = LocalDate.of(2000, 2, 29);
        assertThat(CalendarRules.anniversaries(born, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)))
                .containsExactly(new Occurrence(LocalDate.of(2027, 2, 28), 27));
        assertThat(CalendarRules.anniversaries(born, LocalDate.of(2028, 1, 1), LocalDate.of(2028, 12, 31)))
                .containsExactly(new Occurrence(LocalDate.of(2028, 2, 29), 28));
    }

    @Test
    void theOriginalDayItselfIsNotAnAnniversary() {
        LocalDate born = LocalDate.of(2026, 12, 20);
        assertThat(CalendarRules.anniversaries(born, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))).isEmpty();
    }

    @Test
    void rangeValidation() {
        assertThat(CalendarRules.validateRange(LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 1))).isNotNull();
        assertThat(CalendarRules.validateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 6, 1))).contains("400");
        assertThat(CalendarRules.validateRange(LocalDate.of(2026, 12, 12), LocalDate.of(2027, 12, 12))).isNull();
    }
}
