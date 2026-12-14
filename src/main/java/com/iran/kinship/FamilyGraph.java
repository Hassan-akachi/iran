package com.iran.kinship;

import com.iran.person.Gender;

import java.util.*;

/**
 * An in-memory graph of one family. Pure Java, no Spring, so it is fast to unit test.
 *
 * A family is a GRAPH, not a tree: everyone has two parents, people remarry, etc.
 *   - nodes  = people
 *   - edges  = "parent of" (directed) and "spouse of" (undirected)
 */
public final class FamilyGraph {

    /** birthDate may be null; it decides "older or younger" (ẹ̀gbọ́n vs àbúrò, yaya vs ƙane). */
    public record Node(UUID id, String name, Gender gender, java.time.LocalDate birthDate) {}

    private final Map<UUID, Node> nodes = new LinkedHashMap<>();
    private final Map<UUID, Set<UUID>> parents = new HashMap<>();
    private final Map<UUID, Set<UUID>> children = new HashMap<>();
    private final Map<UUID, Set<UUID>> spouses = new HashMap<>();

    // ---------- building the graph ----------

    public void addPerson(UUID id, String name, Gender gender) {
        addPerson(id, name, gender, null);
    }

    public void addPerson(UUID id, String name, Gender gender, java.time.LocalDate birthDate) {
        nodes.put(id, new Node(id, name, gender == null ? Gender.UNKNOWN : gender, birthDate));
    }

    public void addParentOf(UUID parent, UUID child) {
        requirePerson(parent);
        requirePerson(child);
        children.computeIfAbsent(parent, k -> new LinkedHashSet<>()).add(child);
        parents.computeIfAbsent(child, k -> new LinkedHashSet<>()).add(parent);
    }

    public void addSpouses(UUID a, UUID b) {
        requirePerson(a);
        requirePerson(b);
        spouses.computeIfAbsent(a, k -> new LinkedHashSet<>()).add(b);
        spouses.computeIfAbsent(b, k -> new LinkedHashSet<>()).add(a);
    }

    // ---------- reading the graph ----------

    public boolean contains(UUID id) { return nodes.containsKey(id); }
    public Node node(UUID id) { return nodes.get(id); }
    public Collection<Node> nodes() { return Collections.unmodifiableCollection(nodes.values()); }
    public Set<UUID> parentsOf(UUID id) { return parents.getOrDefault(id, Set.of()); }
    public Set<UUID> childrenOf(UUID id) { return children.getOrDefault(id, Set.of()); }
    public Set<UUID> spousesOf(UUID id) { return spouses.getOrDefault(id, Set.of()); }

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
        Map<UUID, Integer> distance = new LinkedHashMap<>();
        distance.put(id, 0);
        Deque<UUID> queue = new ArrayDeque<>(List.of(id));
        while (!queue.isEmpty()) {
            UUID current = queue.poll();
            for (UUID parent : parentsOf(current)) {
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
     */
    public Map<UUID, Integer> generations() {
        Map<UUID, Integer> memo = new HashMap<>();
        for (UUID id : nodes.keySet()) generationOf(id, memo, new HashSet<>());
        return memo;
    }

    private int generationOf(UUID id, Map<UUID, Integer> memo, Set<UUID> visiting) {
        Integer known = memo.get(id);
        if (known != null) return known;
        if (!visiting.add(id)) return 1; // safety net; cycles are blocked on insert

        int gen = 1;
        if (!parentsOf(id).isEmpty()) {
            for (UUID parent : parentsOf(id)) gen = Math.max(gen, generationOf(parent, memo, visiting) + 1);
        } else {
            for (UUID spouse : spousesOf(id)) {
                if (!parentsOf(spouse).isEmpty()) {
                    gen = Math.max(gen, generationOf(spouse, memo, visiting));
                }
            }
        }
        visiting.remove(id);
        memo.put(id, gen);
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
