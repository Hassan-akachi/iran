package com.iran.memory;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "memories")
@Getter
@Setter
@NoArgsConstructor
public class Memory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "family_id", nullable = false)
    private UUID familyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private MemoryScope scope;

    /** Only for GENERATION memories (the database CHECK enforces this too). */
    private Integer generation;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(length = 5000)
    private String story;

    /** When it happened (not when it was uploaded). Optional: old memories often have no exact date. */
    @Column(name = "memory_date")
    private LocalDate memoryDate;

    @Column(length = 160)
    private String place;

    /**
     * People tagged in the memory, stored in the memory_people join table.
     * LAZY + hibernate.default_batch_fetch_size (application.yml): when a page of 20 memories
     * is shown, Hibernate loads all their tags in ONE extra query, not 20 (no N+1).
     */
    @ElementCollection
    @CollectionTable(name = "memory_people", joinColumns = @JoinColumn(name = "memory_id"))
    @Column(name = "person_id")
    private Set<UUID> personIds = new LinkedHashSet<>();

    /** Who may SEE it (V18). Tags above say who it's ABOUT; being tagged gives no access. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Audience audience = Audience.FAMILY;

    /** Whose household NUCLEAR / EXTENDED means. Null for FAMILY and PEOPLE. */
    @Column(name = "audience_anchor")
    private UUID audienceAnchor;

    /** The chosen people for a PEOPLE memory (memory_viewers). Batch-loaded like the tags. */
    @ElementCollection
    @CollectionTable(name = "memory_viewers", joinColumns = @JoinColumn(name = "memory_id"))
    @Column(name = "person_id")
    private Set<UUID> viewerPersonIds = new LinkedHashSet<>();

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Version
    @Column(nullable = false)
    private int version;

    /** Set in Java (not by the DB default) so the create response already has it. Postgres keeps microseconds. */
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    @PreUpdate
    void touch() {
        updatedAt = OffsetDateTime.now();
    }
}
