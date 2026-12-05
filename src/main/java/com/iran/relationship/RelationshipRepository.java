package com.iran.relationship;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RelationshipRepository extends JpaRepository<Relationship, UUID> {

    List<Relationship> findByFamilyId(UUID familyId);

    Optional<Relationship> findByIdAndFamilyId(UUID id, UUID familyId);
}
