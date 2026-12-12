package com.iran.calendar;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/** One member's answer to one event. UNIQUE(event_id, user_id): answering again updates it. */
@Entity
@Table(name = "event_rsvps")
@Getter
@Setter
@NoArgsConstructor
public class EventRsvp {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private RsvpStatus status;

    /** Extra people coming with them (spouse, children...). */
    @Column(nullable = false)
    private int guests;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();
}
