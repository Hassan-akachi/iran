package com.iran.mail;

import com.iran.auth.User;
import com.iran.auth.UserRepository;
import com.iran.calendar.CalendarDtos.CalendarItem;
import com.iran.calendar.CalendarService;
import com.iran.family.Family;
import com.iran.family.FamilyRepository;
import com.iran.jobs.Outbox;
import com.iran.mail.EmailTemplates.DigestItem;
import com.iran.mail.EmailTemplates.FamilyDigest;
import com.iran.mail.MailConfig.MailSettings;
import com.iran.member.FamilyMember;
import com.iran.member.FamilyMemberRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Sunday 17:00 (Lagos): one email per person summarising each of their families' week:
 * what's coming up in the next 7 days, new memories, new people on the tree.
 *
 * Each user is handled in their own short transaction: claim (user, week) in digest_log with
 * ON CONFLICT DO NOTHING, then queue the email in the same transaction. A second run or a second
 * server finds the row taken and skips: each digest is queued exactly once.
 * Weeks with nothing to say send nothing.
 */
@Component
@ConditionalOnProperty(name = "iran.mail.digest-enabled", havingValue = "true", matchIfMissing = true)
public class WeeklyDigestJob {

    private static final Logger log = LoggerFactory.getLogger(WeeklyDigestJob.class);
    static final ZoneId ZONE = ZoneId.of("Africa/Lagos");

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final UserRepository users;
    private final FamilyMemberRepository members;
    private final FamilyRepository families;
    private final CalendarService calendar;
    private final Outbox outbox;
    private final MailSettings settings;
    private final Unsubscribe unsubscribe;

    public WeeklyDigestJob(JdbcTemplate jdbc, TransactionTemplate tx, UserRepository users, FamilyMemberRepository members,
                           FamilyRepository families, CalendarService calendar, Outbox outbox, MailSettings settings,
                           Unsubscribe unsubscribe) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.users = users;
        this.members = members;
        this.families = families;
        this.calendar = calendar;
        this.outbox = outbox;
        this.settings = settings;
        this.unsubscribe = unsubscribe;
    }

    @Scheduled(cron = "0 0 17 * * SUN", zone = "Africa/Lagos")
    public void run() {
        if (!settings.enabled()) return;
        LocalDate today = LocalDate.now(ZONE);
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<UUID> ids = jdbc.queryForList("SELECT id FROM users WHERE weekly_digest ORDER BY id", UUID.class);
        int sent = 0;
        for (UUID id : ids) {
            try {
                Boolean s = tx.execute(status -> sendOne(id, weekStart, today));
                if (Boolean.TRUE.equals(s)) sent++;
            } catch (RuntimeException e) {
                log.warn("Digest for user {} failed: {}", id, e.getMessage()); // one bad user can't stop the rest
            }
        }
        log.info("Weekly digest: {} emails queued for {} subscribers", sent, ids.size());
    }

    /** @return true if an email was queued. Runs inside a transaction. */
    boolean sendOne(UUID userId, LocalDate weekStart, LocalDate today) {
        User u = users.findById(userId).orElse(null);
        if (u == null || !u.isWeeklyDigest()) return false;
        List<FamilyDigest> digests = new ArrayList<>();
        for (FamilyMember m : members.findByUserId(userId)) {
            Family f = families.findById(m.getFamilyId()).orElse(null);
            if (f != null) digests.add(familyWeek(f, userId, today));
        }
        boolean hasNews = digests.stream().anyMatch(d -> !d.isEmpty());
        int claimed = jdbc.update("INSERT INTO digest_log (user_id, week_start, sent) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                userId, weekStart, hasNews);
        if (claimed == 0 || !hasNews) return false;
        String unsub = unsubscribe.url(settings.publicUrl(), userId, Unsubscribe.Kind.DIGEST);
        EmailSendJob.enqueue(outbox, settings, EmailTemplates.digest(u.getEmail(), u.getDisplayName(), digests, settings.appUrl(), unsub));
        return true;
    }

    FamilyDigest familyWeek(Family f, UUID viewer, LocalDate today) {
        List<DigestItem> coming = calendar.items(f.getId(), viewer, today, today.plusDays(7)).stream()
                .limit(8)
                .map((CalendarItem i) -> new DigestItem(i.date(), i.title(), i.subtitle()))
                .toList();
        Integer memories = jdbc.queryForObject(
                "SELECT count(*) FROM memories WHERE family_id = ? AND audience = 'FAMILY' AND created_at > now() - interval '7 days' AND created_by <> ?",
                Integer.class, f.getId(), viewer);
        List<String> titles = jdbc.queryForList(
                "SELECT title FROM memories WHERE family_id = ? AND audience = 'FAMILY' AND created_at > now() - interval '7 days' AND created_by <> ? "
                        + "ORDER BY created_at DESC LIMIT 3", String.class, f.getId(), viewer);
        Integer people = jdbc.queryForObject(
                "SELECT count(*) FROM persons WHERE family_id = ? AND created_at > now() - interval '7 days'",
                Integer.class, f.getId());
        return new FamilyDigest(f.getName(), coming, memories == null ? 0 : memories, titles, people == null ? 0 : people);
    }
}
