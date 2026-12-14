package com.iran.geo;

import java.text.Normalizer;
import java.util.Locale;

/**
 * One cache key per place, however it's typed: "Ògbómọ̀ṣọ́", "ogbomoso " and "OGBOMOSO" are all
 * "ogbomoso", so the place is looked up once. Punctuation other than commas becomes a space, so
 * "London, UK" stays distinct from "London" (they could be different places).
 */
public final class PlaceKeys {

    private PlaceKeys() {}

    public static String key(String name) {
        if (name == null) return null;
        String s = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        s = s.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9,]+", " ")
                .replaceAll("\\s*,\\s*", ", ")
                .replaceAll("\\s+", " ")
                .replaceAll("^[ ,]+|[ ,]+$", "");
        if (s.isEmpty()) return null;
        return s.length() > 160 ? s.substring(0, 160) : s;
    }
}
