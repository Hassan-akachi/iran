package com.iran.person;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One person on the tree. A person is NOT an account: you can add a great-grandfather or a
 * newborn who will never log in. If that relative signs up later, their account CLAIMS this
 * profile (family_members.person_id), so everything already linked to it stays.
 */
@Entity
@EntityListeners(com.iran.cache.GraphCacheEvictor.class)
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

    @Column(name = "middle_name", length = 80)
    private String middleName;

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

    /** Separate from deathDate: someone may be known to have died without a known date. */
    @Column(name = "is_living", nullable = false)
    private boolean living = true;

    @Column(name = "place_of_birth", length = 120)
    private String placeOfBirth;

    @Column(length = 120)
    private String hometown;

    /** Town or city they live in now (or last lived in). Drives the migration map. */
    @Column(length = 120)
    private String residence;

    @Column(length = 120)
    private String occupation;

    @Column(length = 200)
    private String education;

    @Column(length = 5000)
    private String biography;

    /** Meaning of their Yoruba name, e.g. "The crown has come home". */
    @Column(name = "name_meaning", length = 200)
    private String nameMeaning;

    /** Oríkì: praise poetry recited for the person or their lineage. */
    @Column(name = "oriki", length = 3000)
    private String oriki;

    // ----- contact (only family members can see anything in a family) -----

    @Column(name = "current_address", length = 250)
    private String currentAddress;

    @Column(length = 25)
    private String phone;

    /**
     * EAGER + hibernate.default_batch_fetch_size: loading 50 people loads all their links in
     * one extra query, and the links are ready even after the transaction ends.
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "person_social_links", joinColumns = @JoinColumn(name = "person_id"))
    @OrderColumn(name = "position")
    private List<SocialLink> socialLinks = new ArrayList<>();

    // ----- photo (file in Cloudinary) -----

    @Column(name = "profile_photo_public_id", length = 255)
    private String profilePhotoPublicId;

    @Column(name = "profile_photo_url", length = 500)
    private String profilePhotoUrl;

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

    public String displayName() {
        if (preferredName != null && !preferredName.isBlank()) return preferredName;
        return lastName == null ? firstName : firstName + " " + lastName;
    }
}
