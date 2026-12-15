package com.iran.family;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/** A family's own word for one relationship in one language, replacing the default. */
@Entity
@Table(name = "family_kinship_terms")
@Getter
@Setter
@NoArgsConstructor
public class FamilyKinshipTerm {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "family_id", nullable = false)
    private UUID familyId;

    @Column(nullable = false, length = 2)
    private String lang;

    @Column(name = "term_key", nullable = false, length = 40)
    private String termKey;

    @Column(nullable = false, length = 60)
    private String term;

    @Column(name = "updated_by") // null once the account that set it is deleted
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();
}
