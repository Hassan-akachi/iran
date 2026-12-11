package com.iran.memory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MemoryMediaRepository extends JpaRepository<MemoryMedia, UUID> {

    /** All media for a whole page of memories in one query (WHERE memory_id IN (...)). */
    List<MemoryMedia> findByMemoryIdInOrderByPositionAsc(Collection<UUID> memoryIds);

    void deleteByMemoryId(UUID memoryId);
}
