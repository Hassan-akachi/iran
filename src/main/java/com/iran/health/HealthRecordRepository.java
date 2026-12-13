package com.iran.health;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HealthRecordRepository extends JpaRepository<HealthRecord, UUID> {

    List<HealthRecord> findByPersonIdOrderByCategoryAscNameAsc(UUID personId);

    /** Records of many people at once (the subject's relatives and spouses) in one query. */
    List<HealthRecord> findByFamilyIdAndPersonIdIn(UUID familyId, Collection<UUID> personIds);

    Optional<HealthRecord> findByIdAndFamilyIdAndPersonId(UUID id, UUID familyId, UUID personId);

    Optional<HealthRecord> findByPersonIdAndCategory(UUID personId, HealthCategory category);
}
