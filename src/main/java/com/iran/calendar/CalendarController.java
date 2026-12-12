package com.iran.calendar;

import com.iran.calendar.CalendarDtos.CalendarItem;
import com.iran.calendar.CalendarDtos.EventRequest;
import com.iran.calendar.CalendarDtos.EventResponse;
import com.iran.calendar.CalendarDtos.RsvpRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/families/{familyId}")
public class CalendarController {

    private final CalendarService calendar;
    private final EventService events;

    public CalendarController(CalendarService calendar, EventService events) {
        this.calendar = calendar;
        this.events = events;
    }

    /**
     * Everything in a date range (max 400 days), sorted by date:
     * birthdays, wedding anniversaries, remembrance days (all computed) and events (stored).
     *   GET /calendar?from=2026-12-01&to=2027-01-31
     * Without dates: today and the next 365 days.
     */
    @GetMapping("/calendar")
    public List<CalendarItem> calendar(@PathVariable UUID familyId,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate start = from == null ? LocalDate.now() : from;
        LocalDate end = to == null ? start.plusDays(365) : to;
        return calendar.calendar(familyId, start, end);
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse create(@PathVariable UUID familyId, @Valid @RequestBody EventRequest request) {
        return events.create(familyId, request);
    }

    @GetMapping("/events/{eventId}")
    public EventResponse get(@PathVariable UUID familyId, @PathVariable UUID eventId) {
        return events.get(familyId, eventId);
    }

    @PutMapping("/events/{eventId}")
    public EventResponse update(@PathVariable UUID familyId, @PathVariable UUID eventId,
                                @Valid @RequestBody EventRequest request) {
        return events.update(familyId, eventId, request);
    }

    @DeleteMapping("/events/{eventId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID familyId, @PathVariable UUID eventId) {
        events.delete(familyId, eventId);
    }

    /** PUT, not POST: answering twice replaces your answer. */
    @PutMapping("/events/{eventId}/rsvp")
    public EventResponse rsvp(@PathVariable UUID familyId, @PathVariable UUID eventId,
                              @Valid @RequestBody RsvpRequest request) {
        return events.rsvp(familyId, eventId, request);
    }
}
