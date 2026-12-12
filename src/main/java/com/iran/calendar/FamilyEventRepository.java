package com.iran.calendar;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FamilyEventRepository extends JpaRepository<FamilyEvent, UUID> {

    /** Served by idx_family_events_window (family_id, starts_at). */
    List<FamilyEvent> findByFamilyIdAndStartsAtBetweenOrderByStartsAtAsc(UUID familyId, OffsetDateTime from, OffsetDateTime to);

    Optional<FamilyEvent> findByIdAndFamilyId(UUID id, UUID familyId);
}
