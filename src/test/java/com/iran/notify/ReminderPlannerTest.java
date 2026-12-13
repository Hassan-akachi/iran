package com.iran.notify;

import com.iran.notify.ReminderPlanner.Planned;
import com.iran.notify.ReminderPlanner.Upcoming;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReminderPlannerTest {

    private static final ZoneId LAGOS = ZoneId.of("Africa/Lagos");
    private static final LocalDate TODAY = LocalDate.of(2027, 1, 14);

    private static Upcoming birthday(LocalDate date) {
        return new Upcoming("BIRTHDAY", date, "Tolulope turns 43", "Birthday", "tolu", null, null, true, null);
    }

    @Test
    void remindsOnTheDayAndNDaysBefore() {
        List<Upcoming> items = List.of(birthday(TODAY), birthday(TODAY.plusDays(3)), birthday(TODAY.plusDays(2)));
        List<Planned> plan = ReminderPlanner.plan(items, TODAY, 3, LAGOS);
        assertThat(plan).extracting(Planned::title)
                .containsExactly("Today: Tolulope turns 43", "In 3 days: Tolulope turns 43");
    }

    @Test
    void oneDayBeforeSaysTomorrow() {
        List<Planned> plan = ReminderPlanner.plan(List.of(birthday(TODAY.plusDays(1))), TODAY, 1, LAGOS);
        assertThat(plan).singleElement().extracting(Planned::title).isEqualTo("Tomorrow: Tolulope turns 43");
    }

    @Test
    void zeroDaysBeforeMeansOnlyOnTheDay() {
        assertThat(ReminderPlanner.plan(List.of(birthday(TODAY.plusDays(1))), TODAY, 0, LAGOS)).isEmpty();
    }

    @Test
    void timedEventsUseTheUsersLocalDay() {
        // 23:30 UTC on the 13th is 00:30 on the 14th in Lagos: "Today" for a Lagos user.
        OffsetDateTime start = OffsetDateTime.of(2027, 1, 13, 23, 30, 0, 0, ZoneOffset.UTC);
        Upcoming event = new Upcoming("EVENT", LocalDate.of(2027, 1, 13), "Family call", null, "e1",
                UUID.randomUUID(), start, false, "Online");
        List<Planned> plan = ReminderPlanner.plan(List.of(event), TODAY, 0, LAGOS);
        assertThat(plan).singleElement().satisfies(p -> {
            assertThat(p.title()).isEqualTo("Today: Family call");
            assertThat(p.body()).isEqualTo("00:30 · Online");
        });
    }

    @Test
    void itemKeyIsStableSoTheSameReminderIsNeverSentTwice() {
        Planned a = ReminderPlanner.plan(List.of(birthday(TODAY)), TODAY, 1, LAGOS).get(0);
        Planned b = ReminderPlanner.plan(List.of(birthday(TODAY)), TODAY, 1, LAGOS).get(0);
        assertThat(a.itemKey()).isEqualTo(b.itemKey()).isEqualTo("BIRTHDAY:tolu:2027-01-14");
    }

    @Test
    void dueOnlyAtTheUsersHourInTheirZone() {
        Instant sevenUtc = Instant.parse("2027-01-14T07:00:00Z");      // 08:00 in Lagos
        assertThat(ReminderPlanner.isDue(sevenUtc, LAGOS, 8)).isTrue();
        assertThat(ReminderPlanner.isDue(sevenUtc, ZoneId.of("Europe/London"), 8)).isFalse();
    }
}
