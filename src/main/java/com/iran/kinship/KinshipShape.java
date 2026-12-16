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
 *   Yorùbá   orogún, Hausa kishiya: co-wife                                → CO_SPOUSE
 *
 * So the analyser records all of it once, and each language picks what it needs
 * (see {@link KinshipTerms}; English is {@link KinshipCalculator}).
 *
 * @param up        generations from ME up to the closest shared ancestor
 * @param down      generations from that ancestor down to THEM
 * @param sex       their sex
 * @param side      PATERNAL if the link runs through my father, MATERNAL through my mother
 *                  (grandparents, aunts/uncles, cousins); for half-siblings: through the shared
 *                  father (PATERNAL) or the shared mother (MATERNAL)
 * @param linkSex   sex of the shared ancestor's child on THEIR side: my aunt/uncle for a cousin,
 *                  my sibling for a niece/nephew, the aunt/uncle themself
 * @param older     they were born before me (null = a birth date is missing)
 * @param linkOlder the link on their side was born before the link on mine, e.g. my uncle vs my
 *                  father (for aunts/uncles and cousins), my sibling vs me (for nieces/nephews)
 * @param half      half-siblings (one shared parent)
 * @param via       for in-laws and step-relatives: the relationship to the person who connects us
 * @param viaSex    that person's sex (e.g. "husband's mother" vs "wife's mother")
 * @param bond      BIRTH, or ADOPTIVE / FOSTER when the closest link runs through adoption or
 *                  fostering (an adopted daughter, a foster brother)
 * @param former    the marriage that connects us ended in divorce or separation
 */
public record KinshipShape(Kind kind, int up, int down, Gender sex, Side side, Gender linkSex,
                           Boolean older, Boolean linkOlder, boolean half, KinshipShape via, Gender viaSex,
                           ParentKind bond, boolean former) {

    public enum Kind {
        SELF, PARENT, CHILD, SIBLING, GRANDPARENT, GRANDCHILD, AUNT_UNCLE, NIECE_NEPHEW, COUSIN,
        SPOUSE,
        /** We're married to the same person: co-wives in a polygamous marriage. */
        CO_SPOUSE,
        /** Married to my parent, but not my parent: father's other wife, mother's new husband. */
        STEP_PARENT,
        /** My spouse's child who isn't mine. */
        STEP_CHILD,
        /** My parent is married to their parent, and we share no parent. */
        STEP_SIBLING,
        /** They're married to one of my blood relatives: my brother's wife, my daughter's husband. */
        SPOUSE_OF_RELATIVE,
        /** They're a blood relative of my spouse: my husband's mother, my wife's brother. */
        RELATIVE_OF_SPOUSE,
        IN_LAW_OTHER, NOT_RELATED
    }

    public enum Side { PATERNAL, MATERNAL }

    static KinshipShape of(Kind kind, Gender sex) {
        return new KinshipShape(kind, 0, 0, sex, null, null, null, null, false, null, null, ParentKind.BIRTH, false);
    }

    private static KinshipShape linked(Kind kind, Gender sex, KinshipShape via, Gender viaSex, boolean former) {
        return new KinshipShape(kind, 0, 0, sex, null, null, null, null, false, via, viaSex, ParentKind.BIRTH, former);
    }

    /** Is the bond by adoption or fostering rather than birth? */
    public boolean nonBirth() { return bond != ParentKind.BIRTH; }

    // ------------------------------------------------------------------ analysis

    /** How THEM ({@code b}) is related to ME ({@code a}). */
    public static KinshipShape analyse(FamilyGraph g, UUID a, UUID b) {
        Gender sex = g.node(b).gender();
        if (a.equals(b)) return of(Kind.SELF, sex);
        KinshipShape blood = blood(g, a, b);
        if (blood != null) return blood;

        if (g.spousesOf(a).contains(b)) return linked(Kind.SPOUSE, sex, null, null, g.isFormerCouple(a, b));

        // Co-wives: we share a husband (or, in general, a spouse).
        for (UUID s : current(g, a, g.spousesOf(a))) {
            if (g.spousesOf(b).contains(s)) {
                return linked(Kind.CO_SPOUSE, sex, null, g.node(s).gender(), g.isFormerCouple(a, s) || g.isFormerCouple(b, s));
            }
        }
        // Step-parent: married to one of my parents (for a divorce: only if I was born before it).
        for (UUID p : g.parentsOf(a)) {
            if (g.spousesOf(p).contains(b) && stepWhileMarried(g, p, b, a)) {
                return linked(Kind.STEP_PARENT, sex, of(Kind.PARENT, g.node(p).gender()), g.node(p).gender(), g.isFormerCouple(p, b));
            }
        }
        // Step-child: my spouse's child.
        for (UUID s : current(g, a, g.spousesOf(a))) {
            if (g.childrenOf(s).contains(b) && stepWhileMarried(g, a, s, b)) {
                return linked(Kind.STEP_CHILD, sex, of(Kind.CHILD, sex), g.node(s).gender(), g.isFormerCouple(a, s));
            }
        }
        // Step-sibling: one of my parents is (still) married to one of theirs.
        for (UUID pa : g.parentsOf(a)) {
            for (UUID pb : g.parentsOf(b)) {
                if (g.spousesOf(pa).contains(pb) && !g.isFormerCouple(pa, pb)) {
                    return linked(Kind.STEP_SIBLING, sex, null, null, false);
                }
            }
        }

        for (UUID s : current(g, b, g.spousesOf(b))) {   // my brother's wife, my son's wife
            KinshipShape rel = blood(g, a, s);
            if (rel != null) return linked(Kind.SPOUSE_OF_RELATIVE, sex, rel, g.node(s).gender(), g.isFormerCouple(b, s));
        }
        for (UUID s : current(g, a, g.spousesOf(a))) {   // my wife's mother, my husband's brother
            KinshipShape rel = blood(g, s, b);
            if (rel != null) return linked(Kind.RELATIVE_OF_SPOUSE, sex, rel, g.node(s).gender(), g.isFormerCouple(a, s));
        }
        return g.shortestPath(a, b).isEmpty() ? of(Kind.NOT_RELATED, sex) : of(Kind.IN_LAW_OTHER, sex);
    }

    /**
     * A divorced couple were step-parent and step-child only if the child was born before the
     * divorce: a baby born to my ex-wife and her new husband was never my stepchild.
     */
    private static boolean stepWhileMarried(FamilyGraph g, UUID x, UUID y, UUID child) {
        if (!g.isFormerCouple(x, y)) return true;
        LocalDate ended = g.formerCoupleEnded(x, y), born = g.node(child).birthDate();
        return ended == null || born == null || born.isBefore(ended);
    }

    /** Spouses with current marriages first, so "sister-in-law" beats "former sister-in-law". */
    private static List<UUID> current(FamilyGraph g, UUID me, Set<UUID> spouses) {
        List<UUID> out = new ArrayList<>(spouses);
        out.sort(Comparator.comparing((UUID s) -> g.isFormerCouple(me, s)));
        return out;
    }

    /**
     * Blood relationship through the closest shared ancestor, or null.
     * Tries birth links first, then adoption, then fostering: a birth link wins a tie, so an
     * uncle who adopted his late sister's daughter is her (adoptive) father, while her birth
     * brother is still plainly her brother.
     */
    static KinshipShape blood(FamilyGraph g, UUID a, UUID b) {
        KinshipShape best = null;
        int bestLen = Integer.MAX_VALUE;
        List<ParentKind> order = List.of(ParentKind.BIRTH, ParentKind.ADOPTIVE, ParentKind.FOSTER);
        for (int i = 0; i < order.size(); i++) {
            EnumSet<ParentKind> kinds = EnumSet.copyOf(order.subList(0, i + 1));
            KinshipShape s = blood(g, a, b, kinds, order.get(i));
            if (s != null && s.up() + s.down() < bestLen) {
                best = s;
                bestLen = s.up() + s.down();
            }
        }
        return best;
    }

    private static KinshipShape blood(FamilyGraph g, UUID a, UUID b, Set<ParentKind> kinds, ParentKind bond) {
        Map<UUID, Integer> upA = g.ancestorsWithDistance(a, kinds);
        Map<UUID, Integer> upB = g.ancestorsWithDistance(b, kinds);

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
        UUID aTop = up == 0 ? null : childOfAncestorOnLine(g, a, ca, up, kinds);
        UUID bTop = down == 0 ? null : childOfAncestorOnLine(g, b, ca, down, kinds);

        Side side = null;
        boolean half = false;
        if (kind == Kind.SIBLING) {
            Set<UUID> shared = new HashSet<>(g.parentsOf(a, kinds));
            shared.retainAll(g.parentsOf(b, kinds));
            half = shared.size() == 1 && (g.parentsOf(a, kinds).size() >= 2 || g.parentsOf(b, kinds).size() >= 2);
            if (half) side = sideOf(g.node(shared.iterator().next()).gender());
        } else if (up >= 2) {
            UUID myParent = parentOnLine(g, a, ca, up, kinds);
            if (myParent != null) side = sideOf(g.node(myParent).gender());
        }
        Gender linkSex = bTop == null ? null : g.node(bTop).gender();
        Boolean older = bornBefore(g, b, a);
        Boolean linkOlder = aTop == null || bTop == null ? null : bornBefore(g, bTop, aTop);
        return new KinshipShape(kind, up, down, sex, side, linkSex, older, linkOlder, half, null, null, bond, false);
    }

    private static Side sideOf(Gender g) {
        return g == Gender.MALE ? Side.PATERNAL : g == Gender.FEMALE ? Side.MATERNAL : null;
    }

    /** x's ancestor (or x itself) at distance dist-1 whose parent is the shared ancestor. */
    private static UUID childOfAncestorOnLine(FamilyGraph g, UUID x, UUID ca, int dist, Set<ParentKind> kinds) {
        if (dist == 1) return x;
        Map<UUID, Integer> anc = g.ancestorsWithDistance(x, kinds);
        UUID best = null;
        for (Map.Entry<UUID, Integer> e : anc.entrySet()) {
            if (e.getValue() == dist - 1 && g.parentsOf(e.getKey(), kinds).contains(ca)) {
                if (best == null || e.getKey().compareTo(best) < 0) best = e.getKey(); // stable choice
            }
        }
        return best;
    }

    /** My parent through whom the shared ancestor is reached. */
    private static UUID parentOnLine(FamilyGraph g, UUID a, UUID ca, int up, Set<ParentKind> kinds) {
        for (UUID p : g.parentsOf(a, kinds)) {
            if (p.equals(ca)) return p;
            Integer d = g.ancestorsWithDistance(p, kinds).get(ca);
            if (d != null && d == up - 1) return p;
        }
        return null;
    }

    private static Boolean bornBefore(FamilyGraph g, UUID x, UUID y) {
        LocalDate bx = g.node(x).birthDate(), by = g.node(y).birthDate();
        if (bx == null || by == null || bx.equals(by)) return null; // twins or unknown: no elder/younger
        return bx.isBefore(by);
    }
}
