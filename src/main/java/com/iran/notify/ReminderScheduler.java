package com.iran.notify;

import com.iran.auth.User;
import com.iran.auth.UserRepository;
import com.iran.calendar.CalendarDtos.CalendarItem;
import com.iran.calendar.CalendarService;
import com.iran.member.FamilyMember;
import com.iran.member.FamilyMemberRepository;
import com.iran.notify.ReminderPlanner.Planned;
import com.iran.notify.ReminderPlanner.Upcoming;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Runs at the top of every hour. For each user whose reminder hour it is (in THEIR time zone),
 * it plans today's reminders across all their families and queues one job per reminder.
 *
 * Exactly-once: before queueing, it inserts (user, item, date) into reminder_log with
 * ON CONFLICT DO NOTHING. If the job runs twice, or on two server instances at once, only the
 * first insert succeeds, so each reminder is queued once.
 */
@Component
@ConditionalOnProperty(name = "iran.reminders.enabled", havingValue = "true", matchIfMissing = true)
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final UserRepository users;
    private final FamilyMemberRepository members;
    private final CalendarService calendar;
    private final ReminderQueue queue;
    private final JdbcTemplate jdbc;

    public ReminderScheduler(UserRepository users, FamilyMemberRepository members, CalendarService calendar,
                             ReminderQueue queue, JdbcTemplate jdbc) {
        this.users = users;
        this.members = members;
        this.calendar = calendar;
        this.queue = queue;
        this.jdbc = jdbc;
    }

    /** Minute 0 of every hour, UTC. Users in +05:30 zones get theirs at hh:30 local, which is fine. */
    @Scheduled(cron = "0 0 * * * *", zone = "UTC")
    public void hourly() {
        Instant now = Instant.now();
        int queued = 0;
        for (User user : users.findByRemindersEnabledTrue()) {
            try {
                queued += planFor(user, now);
            } catch (RuntimeException e) {
                // One user's bad data must not stop everyone else's reminders.
                log.error("Reminder planning failed for user {}", user.getId(), e);
            }
        }
        if (queued > 0) log.info("Queued {} reminders", queued);
    }

    int planFor(User user, Instant now) {
        ZoneId zone = zoneOf(user);
        if (!ReminderPlanner.isDue(now, zone, user.getReminderHour())) return 0;
        LocalDate today = now.atZone(zone).toLocalDate();
        int days = user.getReminderDaysBefore();
        int queued = 0;

        for (FamilyMember m : members.findByUserId(user.getId())) {
            List<Upcoming> upcoming = calendar.items(m.getFamilyId(), user.getId(), today.minusDays(1), today.plusDays(days + 1))
                    .stream().map(ReminderScheduler::toUpcoming).toList();
            for (Planned p : ReminderPlanner.plan(upcoming, today, days, zone)) {
                if (claim(user.getId(), m.getFamilyId() + ":" + p.itemKey(), p.remindOn())) {
                    queue.enqueue(new ReminderJob(UUID.randomUUID(), user.getId(), m.getFamilyId(),
                            p.kind(), p.title(), p.body(), p.eventId()));
                    queued++;
                }
            }
        }
        return queued;
    }

    /** true only for the first caller; everyone else sees 0 rows inserted. */
    private boolean claim(UUID userId, String itemKey, LocalDate remindOn) {
        return jdbc.update("""
                INSERT INTO reminder_log (user_id, item_key, remind_on) VALUES (?, ?, ?)
                ON CONFLICT DO NOTHING
                """, userId, itemKey.length() > 200 ? itemKey.substring(0, 200) : itemKey, remindOn) == 1;
    }

    private static ZoneId zoneOf(User user) {
        try {
            return ZoneId.of(user.getTimeZone());
        } catch (DateTimeException e) {
            return ZoneId.of("Africa/Lagos");
        }
    }

    private static Upcoming toUpcoming(CalendarItem i) {
        String key = i.eventId() != null
                ? i.eventId().toString()
                : i.personIds().stream().map(UUID::toString).sorted().collect(Collectors.joining(","));
        return new Upcoming(i.kind().name(), i.date(), i.title(), i.subtitle(), key, i.eventId(),
                i.startsAt(), i.allDay(), i.location());
    }
}
