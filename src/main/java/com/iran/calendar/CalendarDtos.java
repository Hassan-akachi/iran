package com.iran.calendar;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class CalendarDtos {

    private CalendarDtos() {}

    /** What a calendar entry is about. Only EVENT is stored; the rest come from the tree. */
    public enum ItemKind { BIRTHDAY, WEDDING_ANNIVERSARY, REMEMBRANCE, EVENT }

    /**
     * One line in the calendar.
     *  date      the day it falls on (for timed events, the UTC date; the app shows local time from startsAt)
     *  years     age turning / years married / years since (null for events)
     */
    public record CalendarItem(
            ItemKind kind,
            LocalDate date,
            String title,
            String subtitle,
            Integer years,
            List<UUID> personIds,
            UUID eventId,
            EventType eventType,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt,
            boolean allDay,
            String location,
            Integer goingCount,
            RsvpStatus myStatus) {}

    /**
     * Create or update an event. All-day: send allDay=true and date. Timed: send startsAt
     * (with its UTC offset, e.g. 2027-01-10T18:00:00+01:00) and optionally endsAt.
     */
    public record EventRequest(
            @NotBlank @Size(max = 160) String title,
            @NotNull EventType type,
            @Size(max = 4000) String description,
            @Size(max = 200) String location,
            Boolean allDay,
            LocalDate date,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt,
            Integer version) {}

    public record RsvpRequest(@NotNull RsvpStatus status, @Min(0) @Max(20) Integer guests) {}

    public record Attendee(UUID userId, String displayName, RsvpStatus status, int guests) {}

    /** goingCount = people coming, including their guests. */
    public record EventResponse(
            UUID id,
            String title,
            EventType type,
            String description,
            String location,
            boolean allDay,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt,
            UUID createdBy,
            String createdByName,
            boolean canEdit,
            int goingCount,
            int maybeCount,
            int notGoingCount,
            RsvpStatus myStatus,
            int myGuests,
            List<Attendee> attendees,
            int version) {}
}
