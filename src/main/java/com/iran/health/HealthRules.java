package com.iran.health;

import com.iran.kinship.FamilyGraph;
import com.iran.member.Role;

import java.util.*;

/**
 * Who may see, add and change health records. Pure Java, so every rule is unit tested.
 *
 * The key idea: family ROLE decides who can edit the tree, but health data belongs to the
 * PERSON. An admin can't read your ONLY_ME allergy; your sister can read your CLOSE_FAMILY genotype.
 *
 *  - owner   = the account that claimed the profile ("This is me"); null for unclaimed profiles,
 *              e.g. a grandparent who passed away before the app existed
 *  - creator = the account that wrote the record (always sees and can edit their own records)
 */
public final class HealthRules {

    private HealthRules() {}

    /** The facts about one viewer that the rules need. */
    public record Viewer(UUID userId, UUID personId, Role role) {}

    /**
     * "Close family" of a person: parents, children, siblings, spouses, grandparents, grandchildren.
     * The person themself is included. Adoptive and foster parents count: they raised them.
     */
    public static Set<UUID> closeFamily(FamilyGraph g, UUID person) {
        Set<UUID> out = new HashSet<>();
        out.add(person);
        for (UUID parent : g.parentsOf(person)) {
            out.add(parent);
            out.addAll(g.parentsOf(parent));        // grandparents
            out.addAll(g.childrenOf(parent));       // siblings (and half-siblings)
        }
        for (UUID child : g.childrenOf(person)) {
            out.add(child);
            out.addAll(g.childrenOf(child));        // grandchildren
        }
        out.addAll(g.spousesOf(person));
        return out;
    }

    public static boolean canSee(Visibility visibility, UUID owner, UUID creator, Viewer viewer, Set<UUID> closeFamilyOfSubject) {
        if (viewer.userId().equals(owner) || viewer.userId().equals(creator)) return true;
        return switch (visibility) {
            case FAMILY -> true;
            case CLOSE_FAMILY -> viewer.personId() != null && closeFamilyOfSubject.contains(viewer.personId());
            case ONLY_ME -> false;
        };
    }

    /**
     * Adding a record to someone's profile:
     *  - your own profile: always (even a VIEWER owns their health data)
     *  - an unclaimed profile (e.g. a late grandparent): CONTRIBUTOR or higher
     *  - someone else's claimed profile: never; it's their data to share
     */
    public static boolean canAdd(UUID owner, Viewer viewer) {
        if (viewer.userId().equals(owner)) return true;
        return owner == null && viewer.role().atLeast(Role.CONTRIBUTOR);
    }

    /**
     * Changing or deleting a record: the owner, the person who wrote it, or for an unclaimed
     * profile an EDITOR (to tidy up what others entered about a late relative).
     */
    public static boolean canEdit(UUID owner, UUID creator, Viewer viewer) {
        if (viewer.userId().equals(owner) || viewer.userId().equals(creator)) return true;
        return owner == null && viewer.role().atLeast(Role.EDITOR);
    }

    /**
     * Blood relatives of a person within [maxDegree], with their degree: parent = 1,
     * grandparent or sibling = 2, aunt/uncle = 3, first cousin = 4. Spouses are not blood.
     * Degree = steps up to the closest shared ancestor + steps down from it.
     * BIRTH links only: an adoptive father's diabetes isn't in an adopted child's genes.
     */
    public static Map<UUID, Integer> bloodRelatives(FamilyGraph g, UUID person, int maxDegree) {
        Map<UUID, Integer> mine = g.ancestorsWithDistance(person, FamilyGraph.BIRTH_ONLY);
        Map<UUID, Integer> out = new HashMap<>();
        for (FamilyGraph.Node n : g.nodes()) {
            if (n.id().equals(person)) continue;
            Map<UUID, Integer> theirs = g.ancestorsWithDistance(n.id(), FamilyGraph.BIRTH_ONLY);
            int best = Integer.MAX_VALUE;
            for (Map.Entry<UUID, Integer> e : mine.entrySet()) {
                Integer down = theirs.get(e.getKey());
                if (down != null) best = Math.min(best, e.getValue() + down);
            }
            if (best <= maxDegree) out.put(n.id(), best);
        }
        return out;
    }
}
