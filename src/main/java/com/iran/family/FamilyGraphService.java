package com.iran.family;

import com.iran.common.NotFoundException;
import com.iran.family.FamilyDtos.FamilyResponse;
import com.iran.family.FamilyDtos.GraphResponse;
import com.iran.kinship.FamilyGraph;
import com.iran.kinship.KinshipCalculator;
import com.iran.kinship.KinshipResult;
import com.iran.person.Person;
import com.iran.person.PersonDtos.PersonResponse;
import com.iran.person.PersonRepository;
import com.iran.relationship.Relationship;
import com.iran.relationship.RelationshipDtos.RelationshipResponse;
import com.iran.relationship.RelationshipRepository;
import com.iran.relationship.RelationshipType;
import com.iran.cache.CacheConfig;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Loads a whole family in TWO queries (people + relationships) and builds the graph in memory.
 * That avoids the "N+1 query" problem of loading each person's relatives one by one.
 */
@Service
public class FamilyGraphService {

    private final FamilyRepository families;
    private final PersonRepository persons;
    private final RelationshipRepository relationships;
    private final KinshipCalculator kinship = new KinshipCalculator();

    public FamilyGraphService(FamilyRepository families, PersonRepository persons, RelationshipRepository relationships) {
        this.families = families;
        this.persons = persons;
        this.relationships = relationships;
    }

    /** Cached per family; evicted after any change commits (see cache/GraphCacheEvictor). */
    @Cacheable(cacheNames = CacheConfig.GRAPH, key = "#familyId")
    @Transactional(readOnly = true)
    public GraphResponse graph(UUID familyId) {
        Family family = families.findById(familyId)
                .orElseThrow(() -> new NotFoundException("Family " + familyId + " not found"));
        List<Person> people = persons.findByFamilyIdOrderByBirthDateAsc(familyId);
        List<Relationship> rels = relationships.findByFamilyId(familyId);

        FamilyGraph graph = build(people, rels);
        Map<UUID, Integer> gens = graph.generations();
        int maxGen = gens.values().stream().max(Integer::compare).orElse(0);

        return new GraphResponse(
                FamilyResponse.from(family),
                maxGen,
                people.stream().map(p -> PersonResponse.from(p, gens.get(p.getId()))).toList(),
                rels.stream().map(RelationshipResponse::from).toList());
    }

    @Transactional(readOnly = true)
    public KinshipResult kinship(UUID familyId, UUID from, UUID to) {
        FamilyGraph graph = loadGraph(familyId);
        if (!graph.contains(from)) throw new NotFoundException("Person " + from + " not found in this family");
        if (!graph.contains(to)) throw new NotFoundException("Person " + to + " not found in this family");
        return kinship.describe(graph, from, to);
    }

    @Transactional(readOnly = true)
    public FamilyGraph loadGraph(UUID familyId) {
        if (!families.existsById(familyId)) throw new NotFoundException("Family " + familyId + " not found");
        return build(persons.findByFamilyIdOrderByBirthDateAsc(familyId), relationships.findByFamilyId(familyId));
    }

    private FamilyGraph build(List<Person> people, List<Relationship> rels) {
        FamilyGraph g = new FamilyGraph();
        for (Person p : people) g.addPerson(p.getId(), p.displayName(), p.getGender(), p.getBirthDate());
        for (Relationship r : rels) {
            if (r.getType() == RelationshipType.PARENT_OF) {
                g.addParentOf(r.getFromPersonId(), r.getToPersonId(), r.getParentKind());
            } else {
                g.addSpouses(r.getFromPersonId(), r.getToPersonId(), r.endedByChoice(), r.getEndDate());
            }
        }
        return g;
    }
}
