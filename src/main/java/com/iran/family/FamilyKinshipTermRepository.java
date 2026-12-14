package com.iran.family;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FamilyKinshipTermRepository extends JpaRepository<FamilyKinshipTerm, UUID> {

    List<FamilyKinshipTerm> findByFamilyIdAndLang(UUID familyId, String lang);
}
