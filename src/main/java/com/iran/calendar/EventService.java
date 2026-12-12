package com.iran.calendar;

import com.iran.auth.User;
import com.iran.auth.UserRepository;
import com.iran.calendar.CalendarDtos.Attendee;
import com.iran.calendar.CalendarDtos.EventRequest;
import com.iran.calendar.CalendarDtos.EventResponse;
import com.iran.calendar.CalendarDtos.RsvpRequest;
import com.iran.common.DomainRuleException;
import com.iran.common.ForbiddenException;
import com.iran.common.NotFoundException;
import com.iran.member.FamilyAccess;
import com.iran.member.FamilyMember;
import com.iran.member.Role;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class EventService {

    private final FamilyEventRepository events;
    private final EventRsvpRepository rsvps;
    private final UserRepository users;
    private final FamilyAccess access;

    public EventService(FamilyEventRepository events, EventRsvpRepository rsvps, UserRepository users, FamilyAccess access) {
        this.events = events;
        this.rsvps = rsvps;
        this.users = users;
        this.access = access;
    }

    /** People coming, counting the guests each one brings. */
    static int goingCount(Collection<EventRsvp> answers) {
        return answers.stream().filter(r -> r.getStatus() == RsvpStatus.GOING).mapToInt(r -> 1 + r.getGuests()).sum();
    }

    /** Your own events, or anyone's if you're an editor. Same rule as memories. */
    static boolean canEdit(Role role, boolean isCreator) {
        return role.atLeast(Role.EDITOR) || (isCreator && role.atLeast(Role.CONTRIBUTOR));
    }

    @Transactional
    public EventResponse create(UUID familyId, EventRequest req) {
        FamilyMember me = access.require(familyId, Role.CONTRIBUTOR);
        FamilyEvent e = new FamilyEvent();
        e.setFamilyId(familyId);
        e.setCreatedBy(me.getUserId());
        apply(e, req);
        events.save(e);
        return toResponse(e, me);
    }

    @Transactional(readOnly = true)
    public EventResponse get(UUID familyId, UUID eventId) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        return toResponse(find(familyId, eventId), me);
    }

    @Transactional
    public EventResponse update(UUID familyId, UUID eventId, EventRequest req) {
        FamilyMember me = access.require(familyId, Role.CONTRIBUTOR);
        FamilyEvent e = find(familyId, eventId);
        requireEdit(me, e);
        if (req.version() != null && req.version() != e.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(FamilyEvent.class, eventId);
        }
        apply(e, req);
        return toResponse(e, me);
    }

    @Transactional
    public void delete(UUID familyId, UUID eventId) {
        FamilyMember me = access.require(familyId, Role.CONTRIBUTOR);
        FamilyEvent e = find(familyId, eventId);
        requireEdit(me, e);
        events.delete(e); // RSVPs go with it (ON DELETE CASCADE)
    }

    /**
     * Any member, viewers included, can answer. Answering again updates the same row
     * (UNIQUE(event_id, user_id)), so an RSVP is naturally idempotent.
     */
    @Transactional
    public EventResponse rsvp(UUID familyId, UUID eventId, RsvpRequest req) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        FamilyEvent e = find(familyId, eventId);
        EventRsvp answer = rsvps.findByEventIdAndUserId(eventId, me.getUserId()).orElseGet(() -> {
            EventRsvp r = new EventRsvp();
            r.setEventId(eventId);
            r.setUserId(me.getUserId());
            return r;
        });
        answer.setStatus(req.status());
        answer.setGuests(req.status() == RsvpStatus.GOING && req.guests() != null ? req.guests() : 0);
        answer.setUpdatedAt(OffsetDateTime.now());
        rsvps.save(answer);
        return toResponse(e, me);
    }

    // ---------- helpers ----------

    private void apply(FamilyEvent e, EventRequest req) {
        boolean allDay = req.allDay() != null && req.allDay();
        OffsetDateTime start;
        OffsetDateTime end = null;
        if (allDay) {
            if (req.date() == null) throw new DomainRuleException("An all-day event needs a date");
            // Noon UTC keeps the same calendar date for relatives from UTC-11 to UTC+11.
            start = req.date().atTime(LocalTime.NOON).atOffset(ZoneOffset.UTC);
        } else {
            if (req.startsAt() == null) throw new DomainRuleException("A timed event needs startsAt");
            start = req.startsAt();
            end = req.endsAt();
            if (end != null && end.isBefore(start)) throw new DomainRuleException("The event can't end before it starts");
        }
        e.setTitle(req.title().trim());
        e.setType(req.type());
        e.setDescription(blankToNull(req.description()));
        e.setLocation(blankToNull(req.location()));
        e.setAllDay(allDay);
        e.setStartsAt(start);
        e.setEndsAt(end);
    }

    private FamilyEvent find(UUID familyId, UUID eventId) {
        return events.findByIdAndFamilyId(eventId, familyId)
                .orElseThrow(() -> new NotFoundException("Event " + eventId + " not found"));
    }

    private void requireEdit(FamilyMember me, FamilyEvent e) {
        if (!canEdit(me.getRole(), e.getCreatedBy().equals(me.getUserId()))) {
            throw new ForbiddenException("Only the person who created this event, or an editor, can change it");
        }
    }

    /** Answers + names in two queries. */
    private EventResponse toResponse(FamilyEvent e, FamilyMember me) {
        List<EventRsvp> answers = e.getId() == null ? List.of() : rsvps.findByEventId(e.getId());
        Set<UUID> userIds = new HashSet<>();
        userIds.add(e.getCreatedBy());
        answers.forEach(a -> userIds.add(a.getUserId()));
        Map<UUID, String> names = users.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getDisplayName));

        Optional<EventRsvp> mine = answers.stream().filter(a -> a.getUserId().equals(me.getUserId())).findFirst();
        Map<RsvpStatus, Long> counts = answers.stream()
                .collect(Collectors.groupingBy(EventRsvp::getStatus, Collectors.counting()));
        List<Attendee> attendees = answers.stream()
                .sorted(Comparator.comparing(EventRsvp::getStatus).thenComparing(a -> names.getOrDefault(a.getUserId(), "")))
                .map(a -> new Attendee(a.getUserId(), names.get(a.getUserId()), a.getStatus(), a.getGuests()))
                .toList();

        return new EventResponse(e.getId(), e.getTitle(), e.getType(), e.getDescription(), e.getLocation(), e.isAllDay(),
                e.getStartsAt(), e.getEndsAt(), e.getCreatedBy(), names.get(e.getCreatedBy()),
                canEdit(me.getRole(), e.getCreatedBy().equals(me.getUserId())),
                goingCount(answers), counts.getOrDefault(RsvpStatus.MAYBE, 0L).intValue(),
                counts.getOrDefault(RsvpStatus.NOT_GOING, 0L).intValue(),
                mine.map(EventRsvp::getStatus).orElse(null), mine.map(EventRsvp::getGuests).orElse(0),
                attendees, e.getVersion());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
