package com.iran.kinship;

import com.iran.person.Gender;

import java.util.*;

/**
 * An in-memory graph of one family. Pure Java, no Spring, so it is fast to unit test.
 *
 * A family is a GRAPH, not a tree: everyone has two parents, people remarry, a man may have
 * several wives, a child may have birth parents AND adoptive parents.
 *   - nodes  = people
 *   - edges  = "parent of" (directed, with a {@link ParentKind}) and "spouse of" (undirected,
 *              marked when it ended in divorce or separation)
 */
public final class FamilyGraph {

    /** birthDate may be null; it decides "older or younger" (ẹ̀gbọ́n vs àbúrò, yaya vs ƙane). */
    public record Node(UUID id, String name, Gender gender, java.time.LocalDate birthDate) {}

    private final Map<UUID, Node> nodes = new LinkedHashMap<>();
    private final Map<UUID, Set<UUID>> parents = new HashMap<>();
    private final Map<UUID, Set<UUID>> children = new HashMap<>();
    private final Map<UUID, Set<UUID>> spouses = new HashMap<>();
    /** "parent>child" → kind; links added without a kind are BIRTH. */
    private final Map<String, ParentKind> parentKinds = new HashMap<>();
    /** "a|b" (sorted) → end date (may be null) for marriages that ended in divorce or separation. */
    private final Map<String, java.time.LocalDate> formerCouples = new HashMap<>();

    public static final EnumSet<ParentKind> BIRTH_ONLY = EnumSet.of(ParentKind.BIRTH);
    public static final EnumSet<ParentKind> ALL_KINDS = EnumSet.allOf(ParentKind.class);

    // ---------- building the graph ----------

    public void addPerson(UUID id, String name, Gender gender) {
        addPerson(id, name, gender, null);
    }

    public void addPerson(UUID id, String name, Gender gender, java.time.LocalDate birthDate) {
        nodes.put(id, new Node(id, name, gender == null ? Gender.UNKNOWN : gender, birthDate));
    }

    public void addParentOf(UUID parent, UUID child) {
        addParentOf(parent, child, ParentKind.BIRTH);
    }

    public void addParentOf(UUID parent, UUID child, ParentKind kind) {
        requirePerson(parent);
        requirePerson(child);
        children.computeIfAbsent(parent, k -> new LinkedHashSet<>()).add(child);
        parents.computeIfAbsent(child, k -> new LinkedHashSet<>()).add(parent);
        parentKinds.put(parent + ">" + child, kind == null ? ParentKind.BIRTH : kind);
    }

    public void addSpouses(UUID a, UUID b) {
        addSpouses(a, b, false);
    }

    /** @param former the marriage ended in divorce or separation (not widowhood) */
    public void addSpouses(UUID a, UUID b, boolean former) {
        addSpouses(a, b, former, null);
    }

    /** @param ended when the divorce or separation happened (null = not known) */
    public void addSpouses(UUID a, UUID b, boolean former, java.time.LocalDate ended) {
        requirePerson(a);
        requirePerson(b);
        spouses.computeIfAbsent(a, k -> new LinkedHashSet<>()).add(b);
        spouses.computeIfAbsent(b, k -> new LinkedHashSet<>()).add(a);
        if (former) formerCouples.put(coupleKey(a, b), ended);
    }

    // ---------- reading the graph ----------

    public boolean contains(UUID id) { return nodes.containsKey(id); }
    public Node node(UUID id) { return nodes.get(id); }
    public Collection<Node> nodes() { return Collections.unmodifiableCollection(nodes.values()); }
    public Set<UUID> parentsOf(UUID id) { return parents.getOrDefault(id, Set.of()); }
    public Set<UUID> childrenOf(UUID id) { return children.getOrDefault(id, Set.of()); }
    public Set<UUID> spousesOf(UUID id) { return spouses.getOrDefault(id, Set.of()); }

    /** BIRTH, ADOPTIVE or FOSTER; null if there's no such link. */
    public ParentKind parentKind(UUID parent, UUID child) { return parentKinds.get(parent + ">" + child); }

    /** Parents linked by one of these kinds. */
    public Set<UUID> parentsOf(UUID id, Set<ParentKind> kinds) {
        Set<UUID> out = new LinkedHashSet<>();
        for (UUID p : parentsOf(id)) if (kinds.contains(parentKind(p, id))) out.add(p);
        return out;
    }

    public Set<UUID> parentsOf(UUID id, ParentKind kind) { return parentsOf(id, EnumSet.of(kind)); }

    /** True when a and b were married and divorced or separated. */
    public boolean isFormerCouple(UUID a, UUID b) { return formerCouples.containsKey(coupleKey(a, b)); }

    /** When a former couple split up, or null (still married, or the date isn't known). */
    public java.time.LocalDate formerCoupleEnded(UUID a, UUID b) { return formerCouples.get(coupleKey(a, b)); }

    private static String coupleKey(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    // ---------- algorithms ----------

    /**
     * Would adding "parent PARENT_OF child" create a loop (someone becoming their own ancestor)?
     * It would if parent == child, or if parent is already a descendant of child.
     * Breadth-first search downwards from child.
     */
    public boolean wouldCreateCycle(UUID parent, UUID child) {
        if (parent.equals(child)) return true;
        Deque<UUID> queue = new ArrayDeque<>(List.of(child));
        Set<UUID> seen = new HashSet<>(List.of(child));
        while (!queue.isEmpty()) {
            UUID current = queue.poll();
            for (UUID kid : childrenOf(current)) {
                if (kid.equals(parent)) return true;
                if (seen.add(kid)) queue.add(kid);
            }
        }
        return false;
    }

    /**
     * Every ancestor of a person with how many generations up they are.
     * The person themself is included at distance 0. BFS upwards keeps the shortest distance.
     */
    public Map<UUID, Integer> ancestorsWithDistance(UUID id) {
        return ancestorsWithDistance(id, ALL_KINDS);
    }

    /** The same, walking only parent links of these kinds (BIRTH_ONLY for inherited health risks). */
    public Map<UUID, Integer> ancestorsWithDistance(UUID id, Set<ParentKind> kinds) {
        Map<UUID, Integer> distance = new LinkedHashMap<>();
        distance.put(id, 0);
        Deque<UUID> queue = new ArrayDeque<>(List.of(id));
        while (!queue.isEmpty()) {
            UUID current = queue.poll();
            for (UUID parent : parentsOf(current, kinds)) {
                if (!distance.containsKey(parent)) {
                    distance.put(parent, distance.get(current) + 1);
                    queue.add(parent);
                }
            }
        }
        return distance;
    }

    /**
     * Shortest chain of people from one person to another, walking through
     * parents, children and spouses. Classic BFS with a "came from" map.
     * Returns an empty list when there is no connection.
     */
    public List<UUID> shortestPath(UUID from, UUID to) {
        if (!contains(from) || !contains(to)) return List.of();
        Map<UUID, UUID> cameFrom = new HashMap<>();
        Deque<UUID> queue = new ArrayDeque<>(List.of(from));
        Set<UUID> seen = new HashSet<>(List.of(from));
        while (!queue.isEmpty()) {
            UUID current = queue.poll();
            if (current.equals(to)) break;
            for (UUID next : neighbours(current)) {
                if (seen.add(next)) {
                    cameFrom.put(next, current);
                    queue.add(next);
                }
            }
        }
        if (!seen.contains(to)) return List.of();
        LinkedList<UUID> path = new LinkedList<>();
        for (UUID step = to; step != null; step = cameFrom.get(step)) path.addFirst(step);
        return path;
    }

    /**
     * Generation number for everyone: Gen 1 = oldest ancestors.
     * A child is one generation below their highest-numbered parent.
     * Someone with no recorded parents who married in takes their spouse's generation.
     * Adoptive and foster parents count: a child sits one row below whoever raised them, too.
     */
    public Map<UUID, Integer> generations() {
        // Fixed point: start everyone at 1 and keep raising until nothing changes.
        //   with parents:    one below the lowest of them (birth, adoptive or foster)
        //   married in:      level with their partner(s), including partners who also married in
        //                    (a widower's second wife sits beside him, not at Gen 1)
        // Values only go up and are bounded (no cycles), so this ends within a few passes.
        Map<UUID, Integer> gen = new HashMap<>();
        for (UUID id : nodes.keySet()) gen.put(id, 1);
        boolean changed = true;
        for (int pass = 0; changed && pass <= nodes.size(); pass++) {
            changed = false;
            for (UUID id : nodes.keySet()) {
                int g = 1;
                if (!parentsOf(id).isEmpty()) {
                    for (UUID p : parentsOf(id)) g = Math.max(g, gen.get(p) + 1);
                } else {
                    for (UUID s : spousesOf(id)) g = Math.max(g, gen.get(s));
                }
                if (g > gen.get(id)) {
                    gen.put(id, g);
                    changed = true;
                }
            }
        }
        return gen;
    }

    private List<UUID> neighbours(UUID id) {
        List<UUID> all = new ArrayList<>();
        all.addAll(parentsOf(id));
        all.addAll(childrenOf(id));
        all.addAll(spousesOf(id));
        return all;
    }

    private void requirePerson(UUID id) {
        if (!contains(id)) throw new IllegalArgumentException("Unknown person " + id);
    }
}
