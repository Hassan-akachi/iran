package com.iran.kinship;

import com.iran.kinship.KinshipShape.Kind;
import com.iran.person.Gender;

import java.util.*;

/**
 * Works out the English relationship word for two people, e.g. "aunt" or "second cousin".
 *
 * The structure comes from {@link KinshipShape#analyse} (one analyser for every language):
 *   1. Find the closest ancestor both people share (lowest common ancestor).
 *   2. up   = generations from A up to that ancestor
 *      down = generations from that ancestor down to B
 *   3. (up, down) maps to a word:
 *        (0,1) child   (1,0) parent    (1,1) sibling   (2,1) aunt/uncle
 *        (1,2) niece/nephew            (2,2) first cousin
 *        (3,2) first cousin once removed ... and so on.
 * Without a shared ancestor: spouse, co-wife, step-relatives, then in-laws through a spouse.
 * Adoption and fostering add a word ("adopted son", "foster brother"); a divorce adds "former".
 */
public final class KinshipCalculator {

    /** Describes how TO is related to FROM (read: "TO is FROM's ..."). */
    public KinshipResult describe(FamilyGraph g, UUID from, UUID to) {
        if (!g.contains(from) || !g.contains(to)) throw new IllegalArgumentException("Unknown person");

        List<UUID> path = g.shortestPath(from, to);
        List<String> names = path.stream().map(id -> g.node(id).name()).toList();

        if (from.equals(to)) return new KinshipResult("self", true, path, names);
        if (path.isEmpty()) return new KinshipResult("not related", false, path, names);
        return new KinshipResult(label(KinshipShape.analyse(g, from, to)), true, path, names);
    }

    /** The English words for a shape. */
    public static String label(KinshipShape s) {
        String base = base(s);
        if (s.former()) base = "former " + base; // former wife, former stepmother, former co-wife
        return base;
    }

    private static String base(KinshipShape s) {
        Gender g = s.sex();
        return switch (s.kind()) {
            case SELF -> "self";
            case NOT_RELATED -> "not related";
            case PARENT -> bond(s, word(g, "father", "mother", "parent"), "adoptive ", "foster ");
            case CHILD -> bond(s, word(g, "son", "daughter", "child"), "adopted ", "foster ");
            case SIBLING -> bond(s, (s.half() ? "half-" : "") + word(g, "brother", "sister", "sibling"), "adoptive ", "foster ");
            case GRANDPARENT -> byBond(s, greats(s.up() - 2) + "grand" + word(g, "father", "mother", "parent"));
            case GRANDCHILD -> byBond(s, greats(s.down() - 2) + "grand" + word(g, "son", "daughter", "child"));
            case NIECE_NEPHEW -> byBond(s, greats(s.down() - 2) + word(g, "nephew", "niece", "nibling"));
            case AUNT_UNCLE -> byBond(s, greats(s.up() - 2) + word(g, "uncle", "aunt", "parent's sibling"));
            case COUSIN -> {
                int degree = Math.min(s.up(), s.down()) - 1;
                int removed = Math.abs(s.up() - s.down());
                yield byBond(s, ordinal(degree) + " cousin" + (removed > 0 ? " " + times(removed) + " removed" : ""));
            }
            case SPOUSE -> word(g, "husband", "wife", "spouse");
            case CO_SPOUSE -> word(g, "co-husband", "co-wife", "co-spouse");
            case STEP_PARENT -> "step" + word(g, "father", "mother", "parent");
            case STEP_CHILD -> "step" + word(g, "son", "daughter", "child");
            case STEP_SIBLING -> "step" + word(g, "brother", "sister", "sibling");
            case SPOUSE_OF_RELATIVE -> switch (s.via().kind()) {
                // "son-in-law", "sister-in-law"; otherwise "aunt's husband"
                case CHILD -> word(g, "son", "daughter", "child") + "-in-law";
                case SIBLING -> word(g, "brother", "sister", "sibling") + "-in-law";
                default -> label(s.via()) + "'s " + word(g, "husband", "wife", "spouse");
            };
            case RELATIVE_OF_SPOUSE -> switch (s.via().kind()) {
                // "mother-in-law", "brother-in-law"; otherwise "wife's cousin"
                case PARENT -> word(g, "father", "mother", "parent") + "-in-law";
                case SIBLING -> word(g, "brother", "sister", "sibling") + "-in-law";
                default -> word(s.viaSex(), "husband", "wife", "spouse") + "'s " + label(s.via());
            };
            case IN_LAW_OTHER -> "relative by marriage";
        };
    }

    /** "adoptive father", "adopted son", "foster brother". */
    private static String bond(KinshipShape s, String word, String adoptive, String foster) {
        return switch (s.bond()) {
            case BIRTH -> word;
            case ADOPTIVE -> adoptive + word;
            case FOSTER -> foster + word;
        };
    }

    /** Further relatives: "grandmother (by adoption)". */
    private static String byBond(KinshipShape s, String word) {
        return switch (s.bond()) {
            case BIRTH -> word;
            case ADOPTIVE -> word + " (by adoption)";
            case FOSTER -> word + " (by fostering)";
        };
    }

    // ---------- word helpers ----------

    private static String word(Gender g, String male, String female, String neutral) {
        if (g == null) return neutral;
        return switch (g) {
            case MALE -> male;
            case FEMALE -> female;
            case UNKNOWN -> neutral;
        };
    }

    /** 0 → "", 1 → "great-", 2 → "great-great-" */
    private static String greats(int n) {
        return n <= 0 ? "" : "great-".repeat(n);
    }

    private static String ordinal(int n) {
        return switch (n) {
            case 1 -> "first";
            case 2 -> "second";
            case 3 -> "third";
            case 4 -> "fourth";
            default -> n + "th";
        };
    }

    private static String times(int n) {
        return switch (n) {
            case 1 -> "once";
            case 2 -> "twice";
            default -> n + " times";
        };
    }
}
