package com.iran.geo;

import com.iran.family.FamilyGraphService;
import com.iran.member.FamilyAccess;
import com.iran.member.Role;
import com.iran.person.Person;
import com.iran.person.PersonRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MapService {

    private final FamilyAccess access;
    private final PersonRepository persons;
    private final PlaceRepository places;
    private final FamilyGraphService graphs;

    public MapService(FamilyAccess access, PersonRepository persons, PlaceRepository places, FamilyGraphService graphs) {
        this.access = access;
        this.persons = persons;
        this.places = places;
        this.graphs = graphs;
    }

    /**
     * The map for a family. Place names nobody has looked up yet are queued for the background job,
     * and listed as "pending" so the app can say "3 places are still being located".
     */
    @Transactional
    public MigrationMap.Result map(UUID familyId) {
        access.require(familyId, Role.VIEWER);
        List<Person> people = persons.findByFamilyIdOrderByBirthDateAsc(familyId);
        Map<UUID, Integer> gens = generations(familyId);

        Map<String, String> names = new LinkedHashMap<>(); // key → name as typed
        for (Person p : people) {
            for (String n : new String[] {p.getHometown(), p.getPlaceOfBirth(), p.getResidence()}) {
                String k = PlaceKeys.key(n);
                if (k != null) names.putIfAbsent(k, n.strip());
            }
        }
        Map<String, Place> known = places.findByKeyIn(names.keySet()).stream()
                .collect(Collectors.toMap(Place::getKey, Function.identity()));
        names.forEach((k, n) -> {
            if (!known.containsKey(k)) places.remember(n); // e.g. people from a GEDCOM import
        });

        return MigrationMap.build(people.stream()
                .map(p -> new MigrationMap.PersonIn(p.getId(), p.displayName(), gens.getOrDefault(p.getId(), 1),
                        p.isLiving(), p.getHometown(), p.getPlaceOfBirth(), p.getResidence()))
                .toList(), known);
    }

    /** The same generation numbers as the tree's rows. */
    private Map<UUID, Integer> generations(UUID familyId) {
        return graphs.loadGraph(familyId).generations();
    }
}
