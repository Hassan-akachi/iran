package com.iran.relationship;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** One edge in the family graph. */
@Entity
@EntityListeners(com.iran.cache.GraphCacheEvictor.class)
@Table(name = "relationships")
@Getter
@Setter
@NoArgsConstructor
public class Relationship {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "family_id", nullable = false)
    private UUID familyId;

    @Column(name = "from_person_id", nullable = false)
    private UUID fromPersonId;

    @Column(name = "to_person_id", nullable = false)
    private UUID toPersonId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RelationshipType type;

    /** For SPOUSE_OF: wedding date. For PARENT_OF: usually empty (or adoption date). */
    @Column(name = "start_date")
    private LocalDate startDate;

    /** For SPOUSE_OF: divorce or death of a partner. */
    @Column(name = "end_date")
    private LocalDate endDate;
}
