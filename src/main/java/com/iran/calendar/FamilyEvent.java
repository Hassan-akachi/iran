package com.iran.calendar;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/** A reunion, naming ceremony, wedding, meeting... created by a family member. */
@Entity
@Table(name = "family_events")
@Getter
@Setter
@NoArgsConstructor
public class FamilyEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "family_id", nullable = false)
    private UUID familyId;

    @Column(nullable = false, length = 160)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private EventType type;

    @Column(length = 4000)
    private String description;

    @Column(length = 200)
    private String location;

    /** All-day events are stored at 12:00 UTC on their date (see V6 migration). */
    @Column(name = "all_day", nullable = false)
    private boolean allDay;

    @Column(name = "starts_at", nullable = false)
    private OffsetDateTime startsAt;

    @Column(name = "ends_at")
    private OffsetDateTime endsAt;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Version
    @Column(nullable = false)
    private int version;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;
}
