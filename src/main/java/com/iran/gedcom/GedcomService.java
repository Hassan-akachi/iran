package com.iran.gedcom;

import com.iran.common.DomainRuleException;
import com.iran.common.NotFoundException;
import com.iran.family.Family;
import com.iran.family.FamilyRepository;
import com.iran.member.FamilyAccess;
import com.iran.member.Role;
import com.iran.person.Person;
import com.iran.person.PersonRepository;
import com.iran.relationship.Relationship;
import com.iran.relationship.RelationshipRepository;
import com.iran.relationship.RelationshipType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class GedcomService {

    /** 5 MB of text is roughly 20,000 people in a typical export (the controller caps bytes too). */
    public static final int MAX_CHARS = 5_300_000;

    private final FamilyAccess access;
    private final FamilyRepository families;
    private final PersonRepository persons;
    private final RelationshipRepository relationships;

    public GedcomService(FamilyAccess access, FamilyRepository families, PersonRepository persons,
                         RelationshipRepository relationships) {
        this.access = access;
        this.families = families;
        this.persons = persons;
        this.relationships = relationships;
    }

    public record Export(String fileName, String text) {}

    public record ImportResult(boolean dryRun, int people, int parentLinks, int marriages, int alreadyInFamily,
                               List<String> sample, List<String> warnings, int moreWarnings) {}

    @Transactional(readOnly = true)
    public Export export(UUID familyId) {
        access.require(familyId, Role.EDITOR); // a whole-family download: not for every viewer
        Family family = families.findById(familyId).orElseThrow(() -> new NotFoundException("Family not found"));
        List<GedcomWriter.Person> people = persons.findByFamilyIdOrderByBirthDateAsc(familyId).stream()
                .map(p -> new GedcomWriter.Person(p.getId(), p.getFirstName(), p.getMiddleName(), p.getLastName(),
                        p.getMaidenName(), p.getPreferredName(), p.getGender(), p.getBirthDate(), p.getDeathDate(),
                        p.isLiving(), p.getPlaceOfBirth(), p.getOccupation(), p.getBiography()))
                .toList();
        List<GedcomWriter.Link> links = relationships.findByFamilyId(familyId).stream()
                .map(r -> new GedcomWriter.Link(r.getFromPersonId(), r.getToPersonId(),
                        r.getType() == RelationshipType.PARENT_OF, r.getStartDate(), r.getParentKind(),
                        r.getEndReason() == com.iran.relationship.EndReason.DIVORCED, r.getEndDate()))
                .toList();
        String text = GedcomWriter.write(family.getName(), people, links, LocalDate.now());
        String slug = family.getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return new Export((slug.isEmpty() ? "family" : slug) + "-tree.ged", text);
    }

    /**
     * Adds everyone in the file to this family. With dryRun nothing is saved: the app shows the
     * preview (counts, a few names, warnings) and the user confirms. People are added alongside
     * anyone already on the tree; they are not merged.
     */
    @Transactional
    public ImportResult importFile(UUID familyId, String text, boolean dryRun) {
        access.require(familyId, Role.EDITOR);
        if (text == null || text.isBlank()) throw new DomainRuleException("The file is empty");
        if (text.length() > MAX_CHARS) throw new DomainRuleException("The file is too large (5 MB at most)");
        if (!text.stripLeading().replace("﻿", "").startsWith("0 HEAD")) {
            throw new DomainRuleException("This doesn't look like a GEDCOM (.ged) file");
        }

        ImportPlan plan;
        try {
            plan = ImportPlan.of(GedcomReader.read(text));
        } catch (IllegalArgumentException e) {
            throw new DomainRuleException(e.getMessage());
        }
        if (plan.people().isEmpty()) throw new DomainRuleException("No people found in this file");

        int marriages = (int) plan.links().stream().filter(l -> l.type() == ImportPlan.LinkType.SPOUSE_OF).count();
        ImportResult result = new ImportResult(dryRun, plan.people().size(), plan.links().size() - marriages, marriages,
                (int) persons.countByFamilyId(familyId),
                plan.people().stream().limit(8).map(ImportPlan.NewPerson::displayName).toList(),
                plan.warnings(), plan.moreWarnings());
        if (dryRun) return result;

        // People first (to get their ids), then the links, all in one transaction.
        Map<String, UUID> ids = new HashMap<>();
        List<Person> entities = new ArrayList<>();
        for (ImportPlan.NewPerson n : plan.people()) {
            Person p = new Person();
            p.setFamilyId(familyId);
            p.setFirstName(n.firstName());
            p.setMiddleName(n.middleName());
            p.setLastName(n.lastName());
            p.setMaidenName(n.maidenName());
            p.setPreferredName(n.preferredName());
            p.setGender(n.gender());
            p.setBirthDate(n.birthDate());
            p.setDeathDate(n.deathDate());
            p.setLiving(n.living());
            p.setPlaceOfBirth(n.placeOfBirth());
            p.setOccupation(n.occupation());
            p.setBiography(n.biography());
            entities.add(p);
        }
        persons.saveAll(entities);
        for (int i = 0; i < entities.size(); i++) ids.put(plan.people().get(i).key(), entities.get(i).getId());

        List<Relationship> rels = new ArrayList<>();
        for (ImportPlan.NewLink l : plan.links()) {
            Relationship r = new Relationship();
            r.setFamilyId(familyId);
            r.setFromPersonId(ids.get(l.from()));
            r.setToPersonId(ids.get(l.to()));
            r.setType(l.type() == ImportPlan.LinkType.PARENT_OF ? RelationshipType.PARENT_OF : RelationshipType.SPOUSE_OF);
            r.setStartDate(l.startDate());
            if (r.getType() == RelationshipType.PARENT_OF) r.setParentKind(com.iran.kinship.ParentKind.BIRTH);
            rels.add(r);
        }
        relationships.saveAll(rels);
        return result;
    }
}
