package com.iran.memory;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.*;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The memories feed query, built with the JPA Criteria API because every filter is optional.
 * It produces SQL like:
 *
 *   SELECT ... FROM memories m [JOIN memory_people p ON ...]
 *   WHERE m.family_id = ? [AND m.scope = ?] [AND m.generation = ?] [AND p.person_id = ?]
 *         [AND m.memory_date BETWEEN ? AND ?]
 *         AND (m.audience = 'FAMILY' OR m.created_by = :me                       ← privacy (V18)
 *              OR (m.audience = 'NUCLEAR'  AND m.audience_anchor IN (:nuclearAnchors))
 *              OR (m.audience = 'EXTENDED' AND m.audience_anchor IN (:extendedAnchors))
 *              OR (m.audience = 'PEOPLE'   AND EXISTS (SELECT 1 FROM memory_viewers v
 *                                                      WHERE v.memory_id = m.id AND v.person_id = :myPerson)))
 *         [AND (m.created_at < ? OR (m.created_at = ? AND m.id < ?))]   ← the cursor
 *   ORDER BY m.created_at DESC, m.id DESC
 *   LIMIT ?
 *
 * The idx_memories_feed index (family_id, created_at DESC, id DESC) matches this ORDER BY.
 */
@Repository
public class MemorySearch {

    public record Filter(MemoryScope scope, Integer generation, UUID personId, Integer year) {}

    /**
     * What the database needs to know about the reader to decide which memories they may see.
     * personId is null when they haven't claimed a profile: then only FAMILY memories and
     * their own. The anchor sets come from AudienceRules.anchorsSeenBy.
     */
    public record Reader(UUID userId, UUID personId, Set<UUID> nuclearAnchors, Set<UUID> extendedAnchors) {}

    @PersistenceContext
    private EntityManager em;

    public List<Memory> find(UUID familyId, Filter filter, MemoryCursor.Position after, int limit, Reader reader) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Memory> query = cb.createQuery(Memory.class);
        Root<Memory> m = query.from(Memory.class);

        Path<OffsetDateTime> createdAt = m.get("createdAt");
        Path<UUID> id = m.get("id");

        List<Predicate> where = new ArrayList<>();
        where.add(cb.equal(m.get("familyId"), familyId));
        if (filter.scope() != null) where.add(cb.equal(m.get("scope"), filter.scope()));
        if (filter.generation() != null) where.add(cb.equal(m.get("generation"), filter.generation()));
        if (filter.year() != null) {
            Path<LocalDate> date = m.get("memoryDate");
            where.add(cb.between(date, LocalDate.of(filter.year(), 1, 1), LocalDate.of(filter.year(), 12, 31)));
        }
        if (filter.personId() != null) {
            Join<Memory, UUID> tagged = m.join("personIds");
            where.add(cb.equal(tagged, filter.personId()));
        }
        where.add(visibleTo(cb, query, m, reader));
        if (after != null) {
            OffsetDateTime cursorTime = after.createdAt().atOffset(ZoneOffset.UTC);
            where.add(cb.or(
                    cb.lessThan(createdAt, cursorTime),
                    cb.and(cb.equal(createdAt, cursorTime), cb.lessThan(id, after.id()))));
        }

        query.select(m)
                .where(where.toArray(Predicate[]::new))
                .orderBy(cb.desc(createdAt), cb.desc(id));

        return em.createQuery(query).setMaxResults(limit).getResultList();
    }

    /** Generation album counts, counting only memories this reader may see: [generation, count]. */
    public Map<Integer, Long> countByGeneration(UUID familyId, Reader reader) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<Memory> m = query.from(Memory.class);
        query.multiselect(m.get("generation"), cb.count(m))
                .where(cb.equal(m.get("familyId"), familyId),
                        cb.equal(m.get("scope"), MemoryScope.GENERATION),
                        visibleTo(cb, query, m, reader))
                .groupBy(m.get("generation"));
        Map<Integer, Long> out = new HashMap<>();
        for (Object[] row : em.createQuery(query).getResultList()) {
            out.put(((Number) row[0]).intValue(), ((Number) row[1]).longValue());
        }
        return out;
    }

    /** The privacy condition shown in the class comment. */
    private static Predicate visibleTo(CriteriaBuilder cb, CriteriaQuery<?> query, Root<Memory> m, Reader reader) {
        Path<Audience> audience = m.get("audience");
        List<Predicate> any = new ArrayList<>();
        any.add(cb.equal(audience, Audience.FAMILY));
        any.add(cb.equal(m.get("createdBy"), reader.userId()));
        if (!reader.nuclearAnchors().isEmpty()) {
            any.add(cb.and(cb.equal(audience, Audience.NUCLEAR), m.get("audienceAnchor").in(reader.nuclearAnchors())));
        }
        if (!reader.extendedAnchors().isEmpty()) {
            any.add(cb.and(cb.equal(audience, Audience.EXTENDED), m.get("audienceAnchor").in(reader.extendedAnchors())));
        }
        if (reader.personId() != null) {
            // EXISTS, not a join: a join would repeat the memory once per matching row.
            Subquery<UUID> chosen = query.subquery(UUID.class);
            Root<Memory> m2 = chosen.from(Memory.class);
            Join<Memory, UUID> viewer = m2.join("viewerPersonIds");
            chosen.select(m2.get("id")).where(cb.equal(m2, m), cb.equal(viewer, reader.personId()));
            any.add(cb.and(cb.equal(audience, Audience.PEOPLE), cb.exists(chosen)));
        }
        return cb.or(any.toArray(Predicate[]::new));
    }
}
