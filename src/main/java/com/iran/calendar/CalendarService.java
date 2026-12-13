package com.iran.calendar;

import com.iran.calendar.CalendarDtos.ItemKind;
import com.iran.calendar.CalendarDtos.CalendarItem;
import com.iran.calendar.CalendarRules.Occurrence;
import com.iran.common.DomainRuleException;
import com.iran.member.FamilyAccess;
import com.iran.member.FamilyMember;
import com.iran.member.Role;
import com.iran.person.Person;
import com.iran.person.PersonRepository;
import com.iran.relationship.Relationship;
import com.iran.relationship.RelationshipRepository;
import com.iran.relationship.RelationshipType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The family calendar for a date range: yearly occurrences computed from the tree, merged with
 * stored events, sorted by date. Fixed query count: people (1), relationships (1), events (1), RSVPs (1).
 */
@Service
public class CalendarService {

    private final PersonRepository persons;
    private final RelationshipRepository relationships;
    private final FamilyEventRepository events;
    private final EventRsvpRepository rsvps;
    private final FamilyAccess access;

    public CalendarService(PersonRepository persons, RelationshipRepository relationships, FamilyEventRepository events,
                           EventRsvpRepository rsvps, FamilyAccess access) {
        this.persons = persons;
        this.relationships = relationships;
        this.events = events;
        this.rsvps = rsvps;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<CalendarItem> calendar(UUID familyId, LocalDate from, LocalDate to) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        String problem = CalendarRules.validateRange(from, to);
        if (problem != null) throw new DomainRuleException(problem);
        return items(familyId, me.getUserId(), from, to);
    }

    /**
     * The same calendar WITHOUT an access check: for trusted server code such as the reminder job,
     * which runs with no logged-in user. Never call this from a controller.
     */
    @Transactional(readOnly = true)
    public List<CalendarItem> items(UUID familyId, UUID viewerId, LocalDate from, LocalDate to) {
        List<CalendarItem> items = new ArrayList<>();
        List<Person> people = persons.findByFamilyIdOrderByBirthDateAsc(familyId);
        Map<UUID, Person> byId = people.stream().collect(Collectors.toMap(Person::getId, Function.identity()));

        // Birthdays (living) and remembrance days (deceased: date of passing, and their birthday).
        for (Person p : people) {
            String name = p.displayName();
            if (p.isLiving()) {
                for (Occurrence o : CalendarRules.anniversaries(p.getBirthDate(), from, to)) {
                    items.add(auto(ItemKind.BIRTHDAY, o, name + " turns " + o.years(), "Birthday", List.of(p.getId())));
                }
            } else {
                for (Occurrence o : CalendarRules.anniversaries(p.getDeathDate(), from, to)) {
                    items.add(auto(ItemKind.REMEMBRANCE, o, "Remembering " + name,
                            o.years() + (o.years() == 1 ? " year" : " years") + " since " + pronoun(p) + " passed",
                            List.of(p.getId())));
                }
                for (Occurrence o : CalendarRules.anniversaries(p.getBirthDate(), from, to)) {
                    items.add(auto(ItemKind.REMEMBRANCE, o, name + "'s birthday",
                            "Would have been " + o.years(), List.of(p.getId())));
                }
            }
        }

        // Wedding anniversaries for marriages with a wedding date that haven't ended.
        for (Relationship r : relationships.findByFamilyId(familyId)) {
            if (r.getType() != RelationshipType.SPOUSE_OF || r.getStartDate() == null || r.getEndDate() != null) continue;
            Person a = byId.get(r.getFromPersonId());
            Person b = byId.get(r.getToPersonId());
            if (a == null || b == null) continue;
            for (Occurrence o : CalendarRules.anniversaries(r.getStartDate(), from, to)) {
                items.add(auto(ItemKind.WEDDING_ANNIVERSARY, o, a.displayName() + " & " + b.displayName(),
                        o.years() + (o.years() == 1 ? " year" : " years") + " married", List.of(a.getId(), b.getId())));
            }
        }

        // Stored events. Widen the window by 14 hours each side so a timed event that falls on
        // "from" or "to" in any time zone is included; the app places it by local time.
        List<FamilyEvent> window = events.findByFamilyIdAndStartsAtBetweenOrderByStartsAtAsc(familyId,
                from.atStartOfDay().atOffset(ZoneOffset.UTC).minusHours(14),
                to.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC).plusHours(14));
        if (!window.isEmpty()) {
            Map<UUID, List<EventRsvp>> byEvent = rsvps.findByEventIdIn(window.stream().map(FamilyEvent::getId).toList())
                    .stream().collect(Collectors.groupingBy(EventRsvp::getEventId));
            for (FamilyEvent e : window) {
                List<EventRsvp> answers = byEvent.getOrDefault(e.getId(), List.of());
                RsvpStatus mine = answers.stream().filter(x -> x.getUserId().equals(viewerId))
                        .map(EventRsvp::getStatus).findFirst().orElse(null);
                items.add(new CalendarItem(ItemKind.EVENT, e.getStartsAt().withOffsetSameInstant(ZoneOffset.UTC).toLocalDate(),
                        e.getTitle(), e.getLocation(), null, List.of(), e.getId(), e.getType(), e.getStartsAt(), e.getEndsAt(),
                        e.isAllDay(), e.getLocation(), EventService.goingCount(answers), mine));
            }
        }

        items.sort(Comparator.comparing(CalendarItem::date)
                .thenComparing(i -> i.kind() == ItemKind.EVENT ? 1 : 0)
                .thenComparing(CalendarItem::title));
        return items;
    }

    private static CalendarItem auto(ItemKind kind, Occurrence o, String title, String subtitle, List<UUID> people) {
        return new CalendarItem(kind, o.date(), title, subtitle, o.years(), people,
                null, null, null, null, true, null, null, null);
    }

    private static String pronoun(Person p) {
        return switch (p.getGender()) {
            case MALE -> "he";
            case FEMALE -> "she";
            case UNKNOWN -> "they";
        };
    }
}
