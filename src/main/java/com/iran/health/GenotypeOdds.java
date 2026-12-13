package com.iran.health;

import java.util.*;

/**
 * Haemoglobin genotype odds for a couple's children (Mendelian inheritance).
 * Each parent passes on one of their two alleles with equal chance, so there are
 * 4 equally likely combinations. SS and SC are sickle-cell disease.
 *
 *   AS + AS → AA 25%, AS 50%, SS 25%
 */
public final class GenotypeOdds {

    public static final List<String> GENOTYPES = List.of("AA", "AS", "AC", "SS", "SC", "CC");
    private static final String ORDER = "ASC"; // how a pair is written: A first, then S, then C

    private GenotypeOdds() {}

    public record Result(Map<String, Integer> percentByGenotype, int sickleCellPercent) {
        public boolean atRisk() { return sickleCellPercent > 0; }
    }

    public static Result children(String a, String b) {
        String x = normalize(a), y = normalize(b);
        Map<String, Integer> counts = new TreeMap<>(Comparator.comparingInt(GENOTYPES::indexOf));
        for (char p : x.toCharArray()) {
            for (char q : y.toCharArray()) {
                counts.merge(pair(p, q), 1, Integer::sum);
            }
        }
        Map<String, Integer> percent = new LinkedHashMap<>();
        counts.forEach((g, n) -> percent.put(g, n * 25));
        int disease = percent.getOrDefault("SS", 0) + percent.getOrDefault("SC", 0);
        return new Result(percent, disease);
    }

    static String normalize(String genotype) {
        String g = genotype == null ? "" : genotype.trim().toUpperCase(Locale.ROOT);
        if (g.length() != 2 || ORDER.indexOf(g.charAt(0)) < 0 || ORDER.indexOf(g.charAt(1)) < 0) {
            throw new IllegalArgumentException("Unknown genotype: " + genotype);
        }
        return pair(g.charAt(0), g.charAt(1));
    }

    private static String pair(char p, char q) {
        return ORDER.indexOf(p) <= ORDER.indexOf(q) ? "" + p + q : "" + q + p;
    }
}
