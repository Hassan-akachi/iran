package com.iran.memory;

import com.iran.kinship.FamilyGraph;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Who belongs to a memory's audience. Pure Java, unit tested in AudienceRulesTest.
 *
 * Two questions, answered from the same family graph:
 *
 *  members(type, anchor)        "who will see this?"  (the preview before saving)
 *  anchorsSeenBy(type, viewer)  "whose NUCLEAR/EXTENDED memories may I see?"
 *
 * The second is the first turned around, so the feed can filter in SQL with
 * "audience_anchor IN (...)" and keep its cursor pagination (filtering in Java after the
 * query would leave pages short). The test checks both answers agree for every pair of people.
 *
 * Adoptive and foster links count: a household is who you were raised with.
 * Divorced or separated spouses are not "current"; widowed ones stay (a late husband can't read).
 */
public final class AudienceRules {

    private AudienceRules() {}

    public static Set<UUID> members(FamilyGraph g, Audience type, UUID anchor) {
        Set<UUID> out = new LinkedHashSet<>();
        if (anchor == null || !g.contains(anchor)) return out;
        out.add(anchor);
        switch (type) {
            case NUCLEAR -> {
                out.addAll(currentSpouses(g, anchor));
                out.addAll(g.childrenOf(anchor));
            }
            case EXTENDED -> {
                out.addAll(g.parentsOf(anchor));
                out.addAll(siblings(g, anchor));
                out.addAll(currentSpouses(g, anchor));
                out.addAll(g.childrenOf(anchor));
            }
            case FAMILY, PEOPLE -> throw new IllegalArgumentException("Only NUCLEAR and EXTENDED are worked out from an anchor");
        }
        return out;
    }

    /**
     * The anchors whose NUCLEAR or EXTENDED group contains [viewer]:
     *  NUCLEAR   me, my current spouses (I'm in their household), my parents (I'm their child)
     *  EXTENDED  me, my parents, my children, my siblings, my current spouses
     */
    public static Set<UUID> anchorsSeenBy(FamilyGraph g, Audience type, UUID viewer) {
        Set<UUID> out = new LinkedHashSet<>();
        if (viewer == null || !g.contains(viewer)) return out;
        out.add(viewer);
        switch (type) {
            case NUCLEAR -> {
                out.addAll(currentSpouses(g, viewer));
                out.addAll(g.parentsOf(viewer));
            }
            case EXTENDED -> {
                out.addAll(g.parentsOf(viewer));
                out.addAll(g.childrenOf(viewer));
                out.addAll(siblings(g, viewer));
                out.addAll(currentSpouses(g, viewer));
            }
            default -> throw new IllegalArgumentException("Only NUCLEAR and EXTENDED have anchors");
        }
        return out;
    }

    static Set<UUID> currentSpouses(FamilyGraph g, UUID p) {
        Set<UUID> out = new LinkedHashSet<>();
        for (UUID s : g.spousesOf(p)) if (!g.isFormerCouple(p, s)) out.add(s);
        return out;
    }

    /** Anyone who shares a parent (full, half, step through adoption or fostering), not the person. */
    static Set<UUID> siblings(FamilyGraph g, UUID p) {
        Set<UUID> out = new LinkedHashSet<>();
        for (UUID parent : g.parentsOf(p)) out.addAll(g.childrenOf(parent));
        out.remove(p);
        return out;
    }

    /**
     * May this viewer read the memory? The service filters in SQL; this is the same rule for a
     * single memory and for tests.
     */
    public static boolean canSee(FamilyGraph g, Audience audience, UUID anchor, Set<UUID> chosen,
                                 UUID writerUserId, UUID viewerUserId, UUID viewerPersonId) {
        if (viewerUserId.equals(writerUserId)) return true;
        return switch (audience) {
            case FAMILY -> true;
            case PEOPLE -> viewerPersonId != null && chosen.contains(viewerPersonId);
            case NUCLEAR, EXTENDED -> viewerPersonId != null && anchor != null
                    && members(g, audience, anchor).contains(viewerPersonId);
        };
    }
}
