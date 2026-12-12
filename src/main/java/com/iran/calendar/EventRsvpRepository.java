package com.iran.calendar;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventRsvpRepository extends JpaRepository<EventRsvp, UUID> {

    /** RSVPs for a whole calendar window of events in one query. */
    List<EventRsvp> findByEventIdIn(Collection<UUID> eventIds);

    List<EventRsvp> findByEventId(UUID eventId);

    Optional<EventRsvp> findByEventIdAndUserId(UUID eventId, UUID userId);
}
