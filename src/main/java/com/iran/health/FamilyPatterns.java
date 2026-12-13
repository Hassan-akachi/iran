package com.iran.health;

import java.util.*;
import java.util.function.Function;

/**
 * "Runs in the family": the same condition among a person's blood relatives.
 * Works only on records the viewer is allowed to see, so a pattern never leaks a private record.
 */
public final class FamilyPatterns {

    private FamilyPatterns() {}

    /** A record that already passed the privacy check. */
    public record Seen(UUID personId, HealthCategory category, String name) {}

    public record Relative(UUID personId, String label, int degree) {}

    public record Pattern(String condition, List<Relative> relatives) {}

    /**
     * @param relatives blood relatives of the subject with their degree (HealthRules.bloodRelatives)
     * @param labeler   "how is this person related to the subject", e.g. "grandfather"
     */
    public static List<Pattern> find(Collection<Seen> visible, Map<UUID, Integer> relatives,
                                     Function<UUID, String> labeler) {
        // key = lower-case name, so "Hypertension" and "hypertension " group together;
        // the first spelling seen is the one shown.
        Map<String, String> shownName = new LinkedHashMap<>();
        Map<String, Map<UUID, Relative>> byCondition = new LinkedHashMap<>();
        for (Seen r : visible) {
            Integer degree = relatives.get(r.personId());
            if (degree == null || !r.category().countsForPatterns()) continue;
            String key = r.name().trim().toLowerCase(Locale.ROOT);
            shownName.putIfAbsent(key, r.name().trim());
            byCondition.computeIfAbsent(key, k -> new LinkedHashMap<>())
                    .putIfAbsent(r.personId(), new Relative(r.personId(), labeler.apply(r.personId()), degree));
        }
        List<Pattern> out = new ArrayList<>();
        byCondition.forEach((key, people) -> {
            List<Relative> list = new ArrayList<>(people.values());
            list.sort(Comparator.comparingInt(Relative::degree).thenComparing(Relative::label));
            out.add(new Pattern(shownName.get(key), list));
        });
        // Most relatives first, then the closest relative, then alphabetical.
        out.sort(Comparator.<Pattern>comparingInt(p -> -p.relatives().size())
                .thenComparingInt(p -> p.relatives().get(0).degree())
                .thenComparing(Pattern::condition));
        return out;
    }
}
