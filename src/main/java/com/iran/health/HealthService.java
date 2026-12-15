package com.iran.health;

import com.iran.auth.User;
import com.iran.auth.UserRepository;
import com.iran.common.ConflictException;
import com.iran.common.DomainRuleException;
import com.iran.common.ForbiddenException;
import com.iran.common.NotFoundException;
import com.iran.family.FamilyGraphService;
import com.iran.health.HealthDtos.*;
import com.iran.health.HealthRules.Viewer;
import com.iran.kinship.FamilyGraph;
import com.iran.kinship.KinshipCalculator;
import com.iran.member.FamilyAccess;
import com.iran.member.FamilyMember;
import com.iran.member.FamilyMemberRepository;
import com.iran.member.Role;
import com.iran.person.Person;
import com.iran.person.PersonRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Health history. Every read goes through {@link HealthRules#canSee}: records you may not see are
 * dropped before anything is built from them, including family patterns and genotype odds.
 */
@Service
public class HealthService {

    /** Patterns look at relatives up to first cousins (degree 4). */
    static final int PATTERN_DEGREE = 4;

    private final HealthRecordRepository records;
    private final PersonRepository persons;
    private final FamilyMemberRepository members;
    private final UserRepository users;
    private final FamilyAccess access;
    private final FamilyGraphService graphs;
    private final KinshipCalculator kinship = new KinshipCalculator();

    public HealthService(HealthRecordRepository records, PersonRepository persons, FamilyMemberRepository members,
                         UserRepository users, FamilyAccess access, FamilyGraphService graphs) {
        this.records = records;
        this.persons = persons;
        this.members = members;
        this.users = users;
        this.access = access;
        this.graphs = graphs;
    }

    /** Everything about one person's health that the caller is allowed to see. */
    @Transactional(readOnly = true)
    public HealthSummary summary(UUID familyId, UUID personId) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        Person subject = person(familyId, personId);
        Context ctx = context(familyId, me);

        // One query for the subject, their blood relatives and spouses.
        Map<UUID, Integer> relatives = HealthRules.bloodRelatives(ctx.graph, personId, PATTERN_DEGREE);
        Set<UUID> spouses = ctx.graph.spousesOf(personId);
        Set<UUID> wanted = new HashSet<>(relatives.keySet());
        wanted.addAll(spouses);
        wanted.add(personId);
        List<HealthRecord> visible = records.findByFamilyIdAndPersonIdIn(familyId, wanted).stream()
                .filter(ctx::canSee)
                .toList();

        List<HealthRecord> own = visible.stream()
                .filter(r -> r.getPersonId().equals(personId))
                .sorted(Comparator.comparing(HealthRecord::getCategory).thenComparing(HealthRecord::getName))
                .toList();
        Map<UUID, String> creatorNames = users.findAllById(own.stream().map(HealthRecord::getCreatedBy).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(User::getId, User::getDisplayName));

        String genotype = value(visible, personId, HealthCategory.GENOTYPE);
        UUID owner = ctx.ownerOf.get(personId);

        List<FamilyPatterns.Pattern> found = FamilyPatterns.find(
                visible.stream().map(r -> new FamilyPatterns.Seen(r.getPersonId(), r.getCategory(), r.getName())).toList(),
                relatives,
                id -> kinship.describe(ctx.graph, personId, id).label());

        return new HealthSummary(
                personId,
                subject.displayName(),
                personId.equals(me.getPersonId()),
                owner != null,
                HealthRules.canAdd(owner, ctx.viewer),
                genotype,
                value(visible, personId, HealthCategory.BLOOD_GROUP),
                own.stream().map(r -> toResponse(r, ctx, creatorNames.get(r.getCreatedBy()))).toList(),
                found.stream().map(p -> new Pattern(p.condition(), p.relatives().stream()
                        .map(rel -> new PatternRelative(rel.personId(), ctx.graph.node(rel.personId()).name(), rel.label()))
                        .toList())).toList(),
                couples(visible, ctx.graph, genotype, spouses));
    }

    @Transactional
    public RecordResponse add(UUID familyId, UUID personId, RecordRequest req) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        person(familyId, personId);
        Context ctx = context(familyId, me);
        if (!HealthRules.canAdd(ctx.ownerOf.get(personId), ctx.viewer)) {
            throw new ForbiddenException("Only the person themself can add to a claimed profile's health history");
        }
        requireHealthConsent(me.getUserId());
        if (req.category().singleValue() && records.findByPersonIdAndCategory(personId, req.category()).isPresent()) {
            throw new ConflictException("This profile already has a " + label(req.category()) + "; edit it instead");
        }
        HealthRecord r = new HealthRecord();
        r.setFamilyId(familyId);
        r.setPersonId(personId);
        r.setCreatedBy(me.getUserId());
        apply(r, req);
        records.save(r);
        return toResponse(r, ctx, null);
    }

    @Transactional
    public RecordResponse update(UUID familyId, UUID personId, UUID recordId, RecordRequest req) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        Context ctx = context(familyId, me);
        HealthRecord r = editable(familyId, personId, recordId, ctx);
        requireHealthConsent(me.getUserId());
        if (req.version() != null && req.version() != r.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(HealthRecord.class, recordId);
        }
        if (req.category() != r.getCategory()) {
            throw new DomainRuleException("A record can't change category; delete it and add a new one");
        }
        apply(r, req);
        return toResponse(r, ctx, null);
    }

    @Transactional
    public void delete(UUID familyId, UUID personId, UUID recordId) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        records.delete(editable(familyId, personId, recordId, context(familyId, me)));
    }

    // ---------- helpers ----------

    /**
     * Health information is sensitive personal data (Nigeria Data Protection Act 2023, s.30), so
     * writing it needs the writer's explicit consent, given in the app and withdrawable any time.
     * Reading what others shared does not. The message starts with a code the app recognises.
     */
    static final String CONSENT_REQUIRED = "HEALTH_CONSENT_REQUIRED";

    private void requireHealthConsent(UUID userId) {
        boolean given = users.findById(userId).map(u -> u.getHealthConsentAt() != null).orElse(false);
        if (!given) {
            throw new ForbiddenException(CONSENT_REQUIRED + ": please agree to Ìran storing health information first");
        }
    }

    /** Who is asking, who owns which profile, and the family graph: everything the rules need. */
    private final class Context {
        final FamilyGraph graph;
        final Viewer viewer;
        final Map<UUID, UUID> ownerOf; // personId → userId of the account that claimed it
        private final Map<UUID, Set<UUID>> closeCache = new HashMap<>();

        Context(FamilyGraph graph, Viewer viewer, Map<UUID, UUID> ownerOf) {
            this.graph = graph;
            this.viewer = viewer;
            this.ownerOf = ownerOf;
        }

        boolean canSee(HealthRecord r) {
            Set<UUID> close = closeCache.computeIfAbsent(r.getPersonId(), id -> HealthRules.closeFamily(graph, id));
            return HealthRules.canSee(r.getVisibility(), ownerOf.get(r.getPersonId()), r.getCreatedBy(), viewer, close);
        }

        boolean canEdit(HealthRecord r) {
            return HealthRules.canEdit(ownerOf.get(r.getPersonId()), r.getCreatedBy(), viewer);
        }
    }

    private Context context(UUID familyId, FamilyMember me) {
        Map<UUID, UUID> ownerOf = new HashMap<>();
        for (FamilyMember m : members.findByFamilyId(familyId)) {
            if (m.getPersonId() != null) ownerOf.put(m.getPersonId(), m.getUserId());
        }
        return new Context(graphs.loadGraph(familyId), new Viewer(me.getUserId(), me.getPersonId(), me.getRole()), ownerOf);
    }

    /** Hidden and missing look the same (404), so a private record's existence isn't revealed. */
    private HealthRecord editable(UUID familyId, UUID personId, UUID recordId, Context ctx) {
        HealthRecord r = records.findByIdAndFamilyIdAndPersonId(recordId, familyId, personId)
                .filter(ctx::canSee)
                .orElseThrow(() -> new NotFoundException("Health record " + recordId + " not found"));
        if (!ctx.canEdit(r)) throw new ForbiddenException("You can't change this record");
        return r;
    }

    private void apply(HealthRecord r, RecordRequest req) {
        String name = req.name().trim();
        if (req.category() == HealthCategory.GENOTYPE) {
            try {
                name = GenotypeOdds.normalize(name);
            } catch (IllegalArgumentException e) {
                throw new DomainRuleException("Genotype must be one of " + GenotypeOdds.GENOTYPES);
            }
        }
        if (req.category() == HealthCategory.BLOOD_GROUP) {
            name = name.toUpperCase(Locale.ROOT).replace(" ", "");
            if (!List.of("O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-").contains(name)) {
                throw new DomainRuleException("Blood group must be like O+, A-, AB+");
            }
        }
        r.setCategory(req.category());
        r.setName(name);
        r.setDetails(blankToNull(req.details()));
        r.setSinceYear(req.sinceYear());
        r.setHereditary(Boolean.TRUE.equals(req.hereditary()));
        if (req.visibility() != null) r.setVisibility(req.visibility());
    }

    private List<CoupleGenotype> couples(List<HealthRecord> visible, FamilyGraph g, String genotype, Set<UUID> spouses) {
        if (genotype == null) return List.of();
        List<CoupleGenotype> out = new ArrayList<>();
        for (UUID spouse : spouses) {
            String theirs = value(visible, spouse, HealthCategory.GENOTYPE);
            if (theirs == null) continue;
            GenotypeOdds.Result odds = GenotypeOdds.children(genotype, theirs);
            out.add(new CoupleGenotype(spouse, g.node(spouse).name(), theirs, odds.percentByGenotype(), odds.sickleCellPercent()));
        }
        return out;
    }

    private static String value(List<HealthRecord> visible, UUID personId, HealthCategory category) {
        return visible.stream()
                .filter(r -> r.getPersonId().equals(personId) && r.getCategory() == category)
                .map(HealthRecord::getName)
                .findFirst().orElse(null);
    }

    private RecordResponse toResponse(HealthRecord r, Context ctx, String creatorName) {
        return new RecordResponse(r.getId(), r.getCategory(), r.getName(), r.getDetails(), r.getSinceYear(),
                r.isHereditary(), r.getVisibility(), creatorName, ctx.canEdit(r), r.getVersion(), r.getUpdatedAt());
    }

    private Person person(UUID familyId, UUID personId) {
        return persons.findByIdAndFamilyId(personId, familyId)
                .orElseThrow(() -> new NotFoundException("Person " + personId + " not found in this family"));
    }

    private static String label(HealthCategory c) {
        return c == HealthCategory.GENOTYPE ? "genotype" : "blood group";
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
