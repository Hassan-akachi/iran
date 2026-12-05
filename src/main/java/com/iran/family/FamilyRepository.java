package com.iran.family;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Spring Data writes the SQL for save, findById, delete... from this interface alone. */
public interface FamilyRepository extends JpaRepository<Family, UUID> {
}
