package com.iran.geo;

import java.util.*;

/**
 * Builds the family's migration map from people and known places. Pure Java (tested).
 *
 * Each person's journey is up to three stops, in life order:
 *   ROOTS (hometown: where the family is from) → BORN (place of birth) → LIVES (residence now)
 * Consecutive stops in the same place are merged, so "Ogbomoso → Ogbomoso → Lagos" is one move.
 */
public final class MigrationMap {

    private MigrationMap() {}

    public enum Stop { ROOTS, BORN, LIVES }

    /** The facts about one person that the map needs. */
    public record PersonIn(UUID id, String name, int generation, boolean living,
                           String hometown, String placeOfBirth, String residence) {}

    public record Point(String key, String label, double lat, double lng) {}

    public record JourneyStop(Stop stop, String placeKey) {}

    /** A person's path; only stops whose place has coordinates. */
    public record Journey(UUID personId, String name, int generation, boolean living, List<JourneyStop> stops) {}

    /** "Ogbomoso → Lagos": how many people made this move, and in which generations. */
    public record Route(String fromKey, String toKey, int people, SortedSet<Integer> generations) {}

    public record PlaceSummary(Point point, int roots, int born, int livesNow) {}

    public record Result(List<PlaceSummary> places, List<Journey> journeys, List<Route> routes,
                         List<String> pending, List<String> notFound, int peopleWithoutPlaces) {}

    public static Result build(List<PersonIn> people, Map<String, Place> known) {
        Map<String, int[]> counts = new LinkedHashMap<>();           // key → [roots, born, lives]
        Map<String, Route> routes = new LinkedHashMap<>();
        Set<String> pending = new TreeSet<>(), notFound = new TreeSet<>();
        List<Journey> journeys = new ArrayList<>();
        int without = 0;

        for (PersonIn p : people) {
            List<JourneyStop> stops = new ArrayList<>();
            String[][] raw = {{"ROOTS", p.hometown()}, {"BORN", p.placeOfBirth()}, {"LIVES", p.residence()}};
            for (String[] r : raw) {
                String key = PlaceKeys.key(r[1]);
                if (key == null) continue;
                Place place = known.get(key);
                if (place == null || place.getStatus() == Place.Status.PENDING) {
                    pending.add(r[1].strip());
                    continue;
                }
                if (place.getStatus() == Place.Status.NOT_FOUND) {
                    notFound.add(r[1].strip());
                    continue;
                }
                Stop stop = Stop.valueOf(r[0]);
                counts.computeIfAbsent(key, k -> new int[3])[stop.ordinal()]++;
                // Same coordinates as the previous stop → not a move (e.g. born in their hometown).
                if (!stops.isEmpty() && samePlace(known.get(stops.get(stops.size() - 1).placeKey()), place)) continue;
                stops.add(new JourneyStop(stop, key));
            }
            if (stops.isEmpty()) {
                without++;
                continue;
            }
            journeys.add(new Journey(p.id(), p.name(), p.generation(), p.living(), stops));
            for (int i = 1; i < stops.size(); i++) {
                String from = stops.get(i - 1).placeKey(), to = stops.get(i).placeKey();
                Route old = routes.get(from + "→" + to);
                SortedSet<Integer> gens = old == null ? new TreeSet<>() : new TreeSet<>(old.generations());
                gens.add(p.generation());
                routes.put(from + "→" + to, new Route(from, to, old == null ? 1 : old.people() + 1, gens));
            }
        }

        List<PlaceSummary> places = new ArrayList<>();
        counts.forEach((key, c) -> {
            Place pl = known.get(key);
            places.add(new PlaceSummary(new Point(key, pl.getLabel() != null ? shortLabel(pl.getLabel()) : pl.getQuery(),
                    pl.getLat(), pl.getLng()), c[0], c[1], c[2]));
        });
        places.sort(Comparator.comparingInt((PlaceSummary s) -> -(s.roots() + s.born() + s.livesNow()))
                .thenComparing(s -> s.point().label()));
        List<Route> routeList = new ArrayList<>(routes.values());
        routeList.sort(Comparator.comparingInt(Route::people).reversed().thenComparing(Route::fromKey));
        return new Result(places, journeys, routeList, List.copyOf(pending), List.copyOf(notFound), without);
    }

    private static boolean samePlace(Place a, Place b) {
        return a != null && b != null && Math.abs(a.getLat() - b.getLat()) < 1e-4 && Math.abs(a.getLng() - b.getLng()) < 1e-4;
    }

    /** "Ogbomoso, Oyo State, Nigeria" → "Ogbomoso, Nigeria": town and country read best on a map. */
    static String shortLabel(String label) {
        String[] parts = label.split(",\\s*");
        if (parts.length <= 2) return label;
        return parts[0] + ", " + parts[parts.length - 1];
    }
}
