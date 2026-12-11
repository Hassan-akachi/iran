package com.iran.memory;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.*;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The memories feed query, built with the JPA Criteria API because every filter is optional.
 * It produces SQL like:
 *
 *   SELECT ... FROM memories m [JOIN memory_people p ON ...]
 *   WHERE m.family_id = ? [AND m.scope = ?] [AND m.generation = ?] [AND p.person_id = ?]
 *         [AND m.memory_date BETWEEN ? AND ?]
 *         [AND (m.created_at < ? OR (m.created_at = ? AND m.id < ?))]   ← the cursor
 *   ORDER BY m.created_at DESC, m.id DESC
 *   LIMIT ?
 *
 * The idx_memories_feed index (family_id, created_at DESC, id DESC) matches this ORDER BY.
 */
@Repository
public class MemorySearch {

    public record Filter(MemoryScope scope, Integer generation, UUID personId, Integer year) {}

    @PersistenceContext
    private EntityManager em;

    public List<Memory> find(UUID familyId, Filter filter, MemoryCursor.Position after, int limit) {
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
}
