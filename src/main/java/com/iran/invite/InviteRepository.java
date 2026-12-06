package com.iran.invite;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InviteRepository extends JpaRepository<Invite, UUID> {

    Optional<Invite> findByCode(String code);

    /**
     * SELECT ... FOR UPDATE: locks the invite row until our transaction ends.
     * If two relatives accept a single-use invite at the same moment, the second one waits,
     * then sees uses = 1 and is refused. Without the lock both could get in (a race condition).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invite i where i.code = :code")
    Optional<Invite> findByCodeForUpdate(@Param("code") String code);

    Optional<Invite> findByIdAndFamilyId(UUID id, UUID familyId);

    List<Invite> findByFamilyIdOrderByCreatedAtDesc(UUID familyId);

    boolean existsByCode(String code);
}
