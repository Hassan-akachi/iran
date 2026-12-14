package com.iran.person;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data builds these queries from the method names:
 *   findByFamilyIdOrderByBirthDateAsc → SELECT ... WHERE family_id = ? ORDER BY birth_date ASC
 */
public interface PersonRepository extends JpaRepository<Person, UUID> {

    List<Person> findByFamilyIdOrderByBirthDateAsc(UUID familyId);

    long countByFamilyId(UUID familyId);

    Optional<Person> findByIdAndFamilyId(UUID id, UUID familyId);
}
