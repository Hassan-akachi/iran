package com.iran.kinship;

import com.iran.person.Gender;

import java.time.LocalDate;
import java.util.*;

/**
 * The STRUCTURE of a relationship, before any words. English only needs "uncle"; other
 * languages need more:
 *
 *   Arabic   عم / خال      father's brother vs mother's brother          → side
 *   Arabic   ابن عم / ابن عمة  cousin through father's brother or sister  → linkSex
 *   Yorùbá   ẹ̀gbọ́n / àbúrò   elder vs younger sibling (and cousin)        → older
 *   Yorùbá   ẹ̀gbọ́n bàbá      father's ELDER sibling                       → linkOlder
 *   Igbo     nwadiana       child of a SISTER (a daughter of the lineage)  → linkSex
 *   Hausa    kawu / baffa   mother's brother vs father's brother           → side
 *
 * So the analyser records all of it once, and each language picks what it needs
 * (see {@link KinshipTerms}).
 *
 * @param up        generations from ME up to the closest shared ancestor
 * @param down      generations from that ancestor down to THEM
 * @param sex       their sex
 * @param side      PATERNAL if the link runs through my father, MATERNAL through my mother
 *                  (only when up ≥ 2: grandparents, aunts/uncles, cousins)
 * @param linkSex   sex of the shared ancestor's child on THEIR side: my aunt/uncle for a cousin,
 *                  my sibling for a niece/nephew, the aunt/uncle themself
 * @param older     they were born before me (null = a birth date is missing)
 * @param linkOlder the link on their side was born before the link on mine, e.g. my uncle vs my
 *                  father (for aunts/uncles and cousins), my sibling vs me (for nieces/nephews)
 * @param half      half-siblings (one shared parent)
 * @param via       for in-laws: the blood relationship to the person who connects us by marriage
 * @param viaSex    that person's sex (e.g. "husband's mother" vs "wife's mother")
 */
public record KinshipShape(Kind kind, int up, int down, Gender sex, Side side, Gender linkSex,
                           Boolean older, Boolean linkOlder, boolean half, KinshipShape via, Gender viaSex) {

    public enum Kind {
        SELF, PARENT, CHILD, SIBLING, GRANDPARENT, GRANDCHILD, AUNT_UNCLE, NIECE_NEPHEW, COUSIN,
        SPOUSE,
        /** They're married to one of my blood relatives: my brother's wife, my daughter's husband. */
        SPOUSE_OF_RELATIVE,
        /** They're a blood relative of my spouse: my husband's mother, my wife's brother. */
        RELATIVE_OF_SPOUSE,
        IN_LAW_OTHER, NOT_RELATED
    }

    public enum Side { PATERNAL, MATERNAL }

    static KinshipShape of(Kind kind, Gender sex) {
        return new KinshipShape(kind, 0, 0, sex, null, null, null, null, false, null, null);
    }

    // ------------------------------------------------------------------ analysis

    /** How THEM ({@code b}) is related to ME ({@code a}). */
    public static KinshipShape analyse(FamilyGraph g, UUID a, UUID b) {
        Gender sex = g.node(b).gender();
        if (a.equals(b)) return of(Kind.SELF, sex);
        KinshipShape blood = blood(g, a, b);
        if (blood != null) return blood;
        if (g.spousesOf(a).contains(b)) return of(Kind.SPOUSE, sex);

        for (UUID s : g.spousesOf(b)) {               // my brother's wife, my son's wife
            KinshipShape rel = blood(g, a, s);
            if (rel != null) return marriage(Kind.SPOUSE_OF_RELATIVE, sex, rel, g.node(s).gender());
        }
        for (UUID s : g.spousesOf(a)) {               // my wife's mother, my husband's brother
            KinshipShape rel = blood(g, s, b);
            if (rel != null) return marriage(Kind.RELATIVE_OF_SPOUSE, sex, rel, g.node(s).gender());
        }
        return g.shortestPath(a, b).isEmpty() ? of(Kind.NOT_RELATED, sex) : of(Kind.IN_LAW_OTHER, sex);
    }

    private static KinshipShape marriage(Kind kind, Gender sex, KinshipShape via, Gender viaSex) {
        return new KinshipShape(kind, 0, 0, sex, null, null, null, null, false, via, viaSex);
    }

    /** Blood relationship through the closest shared ancestor, or null. */
    static KinshipShape blood(FamilyGraph g, UUID a, UUID b) {
        Map<UUID, Integer> upA = g.ancestorsWithDistance(a);
        Map<UUID, Integer> upB = g.ancestorsWithDistance(b);
        // Treat each person as their own ancestor at distance 0, so parents and children fit the same rule.
        upA = withSelf(upA, a);
        upB = withSelf(upB, b);

        UUID ca = null;
        int up = 0, down = 0;
        for (Map.Entry<UUID, Integer> e : upA.entrySet()) {
            Integer d = upB.get(e.getKey());
            if (d == null) continue;
            if (ca == null || e.getValue() + d < up + down) {
                ca = e.getKey();
                up = e.getValue();
                down = d;
            }
        }
        if (ca == null) return null;

        Gender sex = g.node(b).gender();
        Kind kind;
        if (up == 0) kind = down == 1 ? Kind.CHILD : Kind.GRANDCHILD;
        else if (down == 0) kind = up == 1 ? Kind.PARENT : Kind.GRANDPARENT;
        else if (up == 1 && down == 1) kind = Kind.SIBLING;
        else if (up == 1) kind = Kind.NIECE_NEPHEW;
        else if (down == 1) kind = Kind.AUNT_UNCLE;
        else kind = Kind.COUSIN;

        // The shared ancestor's children on each line ("tops"): my parent and my uncle for a cousin.
        UUID aTop = up == 0 ? null : childOfAncestorOnLine(g, a, ca, up);
        UUID bTop = down == 0 ? null : childOfAncestorOnLine(g, b, ca, down);

        Side side = null;
        if (up >= 2 || (kind == Kind.GRANDPARENT)) {
            UUID myParent = parentOnLine(g, a, ca, up);
            if (myParent != null) {
                Gender ps = g.node(myParent).gender();
                side = ps == Gender.MALE ? Side.PATERNAL : ps == Gender.FEMALE ? Side.MATERNAL : null;
            }
        }
        Gender linkSex = bTop == null ? null : g.node(bTop).gender();
        Boolean older = bornBefore(g, b, a);
        Boolean linkOlder = aTop == null || bTop == null ? null : bornBefore(g, bTop, aTop);
        boolean half = kind == Kind.SIBLING && isHalf(g, a, b);
        return new KinshipShape(kind, up, down, sex, side, linkSex, older, linkOlder, half, null, null);
    }

    private static Map<UUID, Integer> withSelf(Map<UUID, Integer> m, UUID self) {
        Map<UUID, Integer> out = new HashMap<>(m);
        out.put(self, 0);
        return out;
    }

    /** x's ancestor (or x itself) at distance dist-1 whose parent is the shared ancestor. */
    private static UUID childOfAncestorOnLine(FamilyGraph g, UUID x, UUID ca, int dist) {
        if (dist == 1) return x;
        Map<UUID, Integer> anc = g.ancestorsWithDistance(x);
        UUID best = null;
        for (Map.Entry<UUID, Integer> e : anc.entrySet()) {
            if (e.getValue() == dist - 1 && g.parentsOf(e.getKey()).contains(ca)) {
                if (best == null || e.getKey().compareTo(best) < 0) best = e.getKey(); // stable choice
            }
        }
        return best;
    }

    /** My parent through whom the shared ancestor is reached. */
    private static UUID parentOnLine(FamilyGraph g, UUID a, UUID ca, int up) {
        for (UUID p : g.parentsOf(a)) {
            if (p.equals(ca)) return p;
            Integer d = g.ancestorsWithDistance(p).get(ca);
            if (d != null && d == up - 1) return p;
        }
        return null;
    }

    private static Boolean bornBefore(FamilyGraph g, UUID x, UUID y) {
        LocalDate bx = g.node(x).birthDate(), by = g.node(y).birthDate();
        if (bx == null || by == null || bx.equals(by)) return null; // twins or unknown: no elder/younger
        return bx.isBefore(by);
    }

    private static boolean isHalf(FamilyGraph g, UUID a, UUID b) {
        Set<UUID> shared = new HashSet<>(g.parentsOf(a));
        shared.retainAll(g.parentsOf(b));
        return shared.size() == 1 && (g.parentsOf(a).size() == 2 || g.parentsOf(b).size() == 2);
    }
}
