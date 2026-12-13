package com.iran.notify;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Decides which reminders a user gets today. Pure Java (no Spring, no database), unit-tested
 * in ReminderPlannerTest.
 * <p>
 * A user is reminded ON the day of an item and, if they chose N > 0, also N days BEFORE it.
 * Everything is worked out in the user's own time zone.
 */
public final class ReminderPlanner {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private ReminderPlanner() {}

    /** A calendar item, reduced to what reminders need. key identifies the thing (person ids or event id). */
    public record Upcoming(String kind, LocalDate date, String title, String subtitle, String key,
                           UUID eventId, OffsetDateTime startsAt, boolean allDay, String location) {}

    /** One reminder to send today. itemKey + remindOn is the exactly-once key in reminder_log. */
    public record Planned(String itemKey, LocalDate remindOn, String kind, String title, String body, UUID eventId) {}

    /** Is it the user's reminder hour right now, in their time zone? */
    public static boolean isDue(Instant now, ZoneId zone, int reminderHour) {
        return now.atZone(zone).getHour() == reminderHour;
    }

    public static List<Planned> plan(List<Upcoming> items, LocalDate today, int daysBefore, ZoneId zone) {
        List<Planned> out = new ArrayList<>();
        for (Upcoming item : items) {
            LocalDate day = localDay(item, zone);
            long daysUntil = ChronoUnit.DAYS.between(today, day);
            boolean onTheDay = daysUntil == 0;
            boolean advance = daysBefore > 0 && daysUntil == daysBefore;
            if (!onTheDay && !advance) continue;

            String when = daysUntil == 0 ? "Today" : daysUntil == 1 ? "Tomorrow" : "In " + daysUntil + " days";
            out.add(new Planned(
                    item.kind() + ":" + item.key() + ":" + day,
                    today,
                    item.kind(),
                    when + ": " + item.title(),
                    body(item, zone, onTheDay),
                    item.eventId()));
        }
        return out;
    }

    /** Timed events fall on the day of their start in the USER's zone; everything else on its date. */
    static LocalDate localDay(Upcoming item, ZoneId zone) {
        if ("EVENT".equals(item.kind()) && !item.allDay() && item.startsAt() != null) {
            return item.startsAt().atZoneSameInstant(zone).toLocalDate();
        }
        return item.date();
    }

    static String body(Upcoming item, ZoneId zone, boolean onTheDay) {
        return switch (item.kind()) {
            case "BIRTHDAY" -> onTheDay ? "Call or send a message to wish them a happy birthday." : "A birthday is coming up.";
            case "EVENT" -> {
                String time = item.allDay() || item.startsAt() == null
                        ? "All day" : TIME.format(item.startsAt().atZoneSameInstant(zone));
                yield item.location() == null ? time : time + " · " + item.location();
            }
            default -> item.subtitle() == null ? "Open the family calendar" : item.subtitle();
        };
    }
}
