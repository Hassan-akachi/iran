package com.iran.kinship;

import com.iran.person.Gender;

import java.util.*;

/**
 * Works out the relationship word for two people, e.g. "aunt" or "second cousin".
 *
 * Idea (lowest common ancestor):
 *   1. Find all ancestors of A and of B, with how many generations up each one is.
 *   2. Pick the closest ancestor they share.
 *   3. up   = generations from A up to that ancestor
 *      down = generations from that ancestor down to B
 *   4. (up, down) maps to a word:
 *        (0,1) child   (1,0) parent    (1,1) sibling   (2,1) aunt/uncle
 *        (1,2) niece/nephew            (2,2) first cousin
 *        (3,2) first cousin once removed ... and so on.
 * If they share no ancestor, we try in-law relationships through a spouse.
 */
public final class KinshipCalculator {

    /** Describes how TO is related to FROM (read: "TO is FROM's ..."). */
    public KinshipResult describe(FamilyGraph g, UUID from, UUID to) {
        if (!g.contains(from) || !g.contains(to)) throw new IllegalArgumentException("Unknown person");

        List<UUID> path = g.shortestPath(from, to);
        List<String> names = path.stream().map(id -> g.node(id).name()).toList();

        if (from.equals(to)) return new KinshipResult("self", true, path, names);
        if (path.isEmpty()) return new KinshipResult("not related", false, path, names);

        String label = bloodLabel(g, from, to);
        if (label == null) label = marriageLabel(g, from, to);
        return new KinshipResult(label, true, path, names);
    }

    // ---------- blood relatives ----------

    String bloodLabel(FamilyGraph g, UUID a, UUID b) {
        Map<UUID, Integer> upA = g.ancestorsWithDistance(a);
        Map<UUID, Integer> upB = g.ancestorsWithDistance(b);

        UUID best = null;
        int bestUp = 0, bestDown = 0;
        for (Map.Entry<UUID, Integer> e : upA.entrySet()) {
            Integer down = upB.get(e.getKey());
            if (down == null) continue;
            int up = e.getValue();
            if (best == null || up + down < bestUp + bestDown) {
                best = e.getKey();
                bestUp = up;
                bestDown = down;
            }
        }
        if (best == null) return null;

        Gender gb = g.node(b).gender();
        int up = bestUp, down = bestDown;

        if (up == 0) return descendantWord(down, gb);
        if (down == 0) return ancestorWord(up, gb);
        if (up == 1 && down == 1) return (isHalfSibling(g, a, b) ? "half-" : "") + word(gb, "brother", "sister", "sibling");
        if (up == 1) return greats(down - 2) + word(gb, "nephew", "niece", "nibling");
        if (down == 1) return greats(up - 2) + word(gb, "uncle", "aunt", "parent's sibling");

        int degree = Math.min(up, down) - 1;
        int removed = Math.abs(up - down);
        return ordinal(degree) + " cousin" + (removed > 0 ? " " + times(removed) + " removed" : "");
    }

    private String descendantWord(int down, Gender g) {
        String child = word(g, "son", "daughter", "child");
        if (down == 1) return child;
        return greats(down - 2) + "grand" + child;
    }

    private String ancestorWord(int up, Gender g) {
        String parent = word(g, "father", "mother", "parent");
        if (up == 1) return parent;
        return greats(up - 2) + "grand" + parent;
    }

    private boolean isHalfSibling(FamilyGraph g, UUID a, UUID b) {
        Set<UUID> shared = new HashSet<>(g.parentsOf(a));
        shared.retainAll(g.parentsOf(b));
        return shared.size() == 1 && (g.parentsOf(a).size() == 2 || g.parentsOf(b).size() == 2);
    }

    // ---------- relatives by marriage ----------

    private String marriageLabel(FamilyGraph g, UUID a, UUID b) {
        Gender gb = g.node(b).gender();

        if (g.spousesOf(a).contains(b)) return word(gb, "husband", "wife", "spouse");

        // B is married to one of A's blood relatives: "aunt's husband", "son-in-law", "sister-in-law"
        for (UUID s : g.spousesOf(b)) {
            String rel = bloodLabel(g, a, s);
            if (rel == null) continue;
            if (isChildWord(rel)) return word(gb, "son", "daughter", "child") + "-in-law";
            if (isSiblingWord(rel)) return word(gb, "brother", "sister", "sibling") + "-in-law";
            return rel + "'s " + word(gb, "husband", "wife", "spouse");
        }

        // B is a blood relative of A's spouse: "mother-in-law", "brother-in-law", "wife's cousin"
        for (UUID s : g.spousesOf(a)) {
            String rel = bloodLabel(g, s, b);
            if (rel == null) continue;
            if (isParentWord(rel)) return word(gb, "father", "mother", "parent") + "-in-law";
            if (isSiblingWord(rel)) return word(gb, "brother", "sister", "sibling") + "-in-law";
            Gender gs = g.node(s).gender();
            return word(gs, "husband", "wife", "spouse") + "'s " + rel;
        }

        return "relative by marriage";
    }

    private boolean isChildWord(String w) { return w.equals("son") || w.equals("daughter") || w.equals("child"); }
    private boolean isParentWord(String w) { return w.equals("father") || w.equals("mother") || w.equals("parent"); }
    private boolean isSiblingWord(String w) { return w.equals("brother") || w.equals("sister") || w.equals("sibling"); }

    // ---------- word helpers ----------

    private String word(Gender g, String male, String female, String neutral) {
        return switch (g) {
            case MALE -> male;
            case FEMALE -> female;
            case UNKNOWN -> neutral;
        };
    }

    /** 0 → "", 1 → "great-", 2 → "great-great-" */
    private String greats(int n) {
        return n <= 0 ? "" : "great-".repeat(n);
    }

    private String ordinal(int n) {
        return switch (n) {
            case 1 -> "first";
            case 2 -> "second";
            case 3 -> "third";
            case 4 -> "fourth";
            default -> n + "th";
        };
    }

    private String times(int n) {
        return switch (n) {
            case 1 -> "once";
            case 2 -> "twice";
            default -> n + " times";
        };
    }
}
