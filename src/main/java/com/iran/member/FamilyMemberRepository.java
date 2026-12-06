package com.iran.member;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FamilyMemberRepository extends JpaRepository<FamilyMember, UUID> {

    Optional<FamilyMember> findByFamilyIdAndUserId(UUID familyId, UUID userId);

    Optional<FamilyMember> findByIdAndFamilyId(UUID id, UUID familyId);

    List<FamilyMember> findByFamilyId(UUID familyId);

    List<FamilyMember> findByUserId(UUID userId);

    boolean existsByFamilyIdAndPersonId(UUID familyId, UUID personId);
}
