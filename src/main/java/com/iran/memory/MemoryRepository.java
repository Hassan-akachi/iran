package com.iran.memory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MemoryRepository extends JpaRepository<Memory, UUID> {

    Optional<Memory> findByIdAndFamilyId(UUID id, UUID familyId);

    /** One GROUP BY query for all generation albums: rows of [generation, count]. */
    @Query("""
            select m.generation, count(m) from Memory m
            where m.familyId = :familyId and m.scope = com.iran.memory.MemoryScope.GENERATION
            group by m.generation
            """)
    List<Object[]> countByGeneration(@Param("familyId") UUID familyId);
}
