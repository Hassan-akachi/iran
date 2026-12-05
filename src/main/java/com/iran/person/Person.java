package com.iran.person;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** One person on the tree. Maps to the "persons" table created in V1__init.sql. */
@Entity
@Table(name = "persons")
@Getter
@Setter
@NoArgsConstructor
public class Person {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Plain id column instead of @ManyToOne: we always load a family's people together. */
    @Column(name = "family_id", nullable = false)
    private UUID familyId;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "last_name", length = 80)
    private String lastName;

    /** Surname before marriage, e.g. "Akande". */
    @Column(name = "maiden_name", length = 80)
    private String maidenName;

    /** How the family calls them, e.g. "Pa Adewale", "Mama Abike". */
    @Column(name = "preferred_name", length = 80)
    private String preferredName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Gender gender = Gender.UNKNOWN;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    @Column(name = "death_date")
    private LocalDate deathDate;

    @Column(length = 120)
    private String hometown;

    @Column(length = 120)
    private String occupation;

    /** Meaning of their Yoruba name, e.g. "The crown has come home". */
    @Column(name = "name_meaning", length = 200)
    private String nameMeaning;

    /**
     * Optimistic locking: Hibernate adds "WHERE version = ?" to every UPDATE.
     * If two relatives edit the same person at once, the second save fails (HTTP 409)
     * instead of silently overwriting the first.
     */
    @Version
    @Column(nullable = false)
    private int version;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    @PreUpdate
    void touch() {
        updatedAt = OffsetDateTime.now();
    }

    public boolean isLiving() {
        return deathDate == null;
    }

    public String displayName() {
        if (preferredName != null && !preferredName.isBlank()) return preferredName;
        return lastName == null ? firstName : firstName + " " + lastName;
    }
}
