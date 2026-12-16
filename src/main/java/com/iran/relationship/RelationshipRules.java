package com.iran.relationship;

import com.iran.kinship.FamilyGraph;
import com.iran.kinship.ParentKind;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The family rules, as pure functions (unit tested in RelationshipRulesTest).
 * Each returns null when fine, or the message to show.
 *
 *  - nobody is their own parent or spouse; no cycles (nobody becomes their own ancestor)
 *  - at most two parents of EACH kind: two birth parents, two adoptive, two foster
 *  - one link per pair: someone can't be both a birth and an adoptive parent of the same child
 *  - several spouses are fine (polygamous marriages, remarriage after divorce or death)
 *  - parent kind only on PARENT_OF; end reason only on SPOUSE_OF; the end can't come before the start
 */
public final class RelationshipRules {

    private RelationshipRules() {}

    public static String checkDates(LocalDate start, LocalDate end) {
        return start != null && end != null && end.isBefore(start) ? "End date cannot be before start date" : null;
    }

    public static String checkParent(FamilyGraph g, UUID parent, UUID child, ParentKind kind, EndReason endReason) {
        if (endReason != null) return "Only a marriage can have an end reason";
        if (g.parentsOf(child).contains(parent)) return "This parent link already exists";
        if (g.parentsOf(child, kind).size() >= 2) {
            return switch (kind) {
                case BIRTH -> "This person already has two birth parents. Add an adoptive or foster parent instead";
                case ADOPTIVE -> "This person already has two adoptive parents";
                case FOSTER -> "This person already has two foster parents";
            };
        }
        if (g.wouldCreateCycle(parent, child)) return "That would make someone their own ancestor";
        return null;
    }

    public static String checkSpouse(FamilyGraph g, UUID a, UUID b, ParentKind kind) {
        if (kind != null) return "Only a parent link can have a parent kind";
        if (g.spousesOf(a).contains(b)) return "These two are already married";
        if (g.ancestorsWithDistance(a).containsKey(b) || g.ancestorsWithDistance(b).containsKey(a)) {
            return "A parent or grandparent can't also be a spouse";
        }
        return null;
    }
}
