package com.iran.remembrance;

import com.iran.common.DomainRuleException;
import com.iran.common.ForbiddenException;
import com.iran.common.NotFoundException;
import com.iran.member.FamilyAccess;
import com.iran.member.FamilyMember;
import com.iran.member.Role;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Remembrance pages: anyone in the family (viewers too) can light a candle for a relative who has
 * passed, with or without a few words. Every tribute is a candle; the count is the page's headline.
 */
@Service
public class RemembranceService {

    public record Tribute(UUID id, UUID authorId, String authorName, String message, OffsetDateTime createdAt, boolean canDelete) {}

    public record Remembrance(UUID personId, int candles, int lighters, boolean litByMeToday, List<Tribute> tributes) {}

    static final int SHOWN = 100;

    private final JdbcTemplate jdbc;
    private final FamilyAccess access;

    public RemembranceService(JdbcTemplate jdbc, FamilyAccess access) {
        this.jdbc = jdbc;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public Remembrance get(UUID familyId, UUID personId) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        requireDeparted(familyId, personId);
        return load(personId, me);
    }

    /**
     * A message adds a tribute. A candle with no words counts once per person per day, so tapping
     * the button repeatedly doesn't inflate the count (and is safe to retry).
     */
    @Transactional
    public Remembrance add(UUID familyId, UUID personId, String message) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        requireDeparted(familyId, personId);
        String text = message == null || message.isBlank() ? null : message.trim();
        if (text != null && text.length() > 1000) throw new DomainRuleException("A tribute can be up to 1000 characters");
        if (text == null) {
            Integer today = jdbc.queryForObject("""
                    SELECT count(*) FROM tributes WHERE person_id = ? AND author_id = ? AND message IS NULL
                    AND created_at >= date_trunc('day', now() AT TIME ZONE 'Africa/Lagos') AT TIME ZONE 'Africa/Lagos'""",
                    Integer.class, personId, me.getUserId());
            if (today != null && today > 0) return load(personId, me);
        }
        jdbc.update("INSERT INTO tributes (family_id, person_id, author_id, message) VALUES (?, ?, ?, ?)",
                familyId, personId, me.getUserId(), text);
        return load(personId, me);
    }

    /** The author can remove their own tribute; admins can remove any (moderation). */
    @Transactional
    public Remembrance delete(UUID familyId, UUID personId, UUID tributeId) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        UUID author = jdbc.query("SELECT author_id FROM tributes WHERE id = ? AND person_id = ? AND family_id = ?",
                (rs, i) -> rs.getObject(1, UUID.class), tributeId, personId, familyId).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("Tribute not found"));
        if (!author.equals(me.getUserId()) && !me.getRole().atLeast(Role.ADMIN)) {
            throw new ForbiddenException("Only the person who wrote it, or an admin, can remove a tribute");
        }
        jdbc.update("DELETE FROM tributes WHERE id = ?", tributeId);
        return load(personId, me);
    }

    private void requireDeparted(UUID familyId, UUID personId) {
        Boolean living = jdbc.query("SELECT is_living FROM persons WHERE id = ? AND family_id = ?",
                (rs, i) -> rs.getBoolean(1), personId, familyId).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("Person not found"));
        if (living) throw new DomainRuleException("Remembrance pages are for relatives who have passed");
    }

    private Remembrance load(UUID personId, FamilyMember me) {
        boolean admin = me.getRole().atLeast(Role.ADMIN);
        var counts = jdbc.queryForMap("""
                SELECT count(*) AS candles, count(DISTINCT author_id) AS lighters,
                       bool_or(author_id = ? AND created_at >= date_trunc('day', now() AT TIME ZONE 'Africa/Lagos') AT TIME ZONE 'Africa/Lagos') AS mine
                FROM tributes WHERE person_id = ?""", me.getUserId(), personId);
        List<Tribute> tributes = jdbc.query("""
                SELECT t.id, t.author_id, u.display_name, t.message, t.created_at
                FROM tributes t JOIN users u ON u.id = t.author_id
                WHERE t.person_id = ? AND t.message IS NOT NULL
                ORDER BY t.created_at DESC LIMIT ?""",
                (rs, i) -> {
                    UUID author = rs.getObject(2, UUID.class);
                    return new Tribute(rs.getObject(1, UUID.class), author, rs.getString(3), rs.getString(4),
                            rs.getObject(5, OffsetDateTime.class), admin || author.equals(me.getUserId()));
                }, personId, SHOWN);
        return new Remembrance(personId, ((Number) counts.get("candles")).intValue(),
                ((Number) counts.get("lighters")).intValue(), Boolean.TRUE.equals(counts.get("mine")), tributes);
    }
}
