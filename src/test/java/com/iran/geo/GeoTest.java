package com.iran.geo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

class GeoTest {

    static Place place(String key, Double lat, Double lng, Place.Status status) {
        Place p = new Place();
        p.setKey(key);
        p.setQuery(key);
        p.setLat(lat);
        p.setLng(lng);
        p.setStatus(status);
        p.setLabel(key.substring(0, 1).toUpperCase() + key.substring(1) + ", Some State, Nigeria");
        return p;
    }

    static Map<String, Place> known(Place... ps) {
        Map<String, Place> m = new HashMap<>();
        for (Place p : ps) m.put(p.getKey(), p);
        return m;
    }

    @Test
    void keysIgnoreAccentsCaseAndSpacing() {
        assertThat(PlaceKeys.key("Ògbómọ̀ṣọ́")).isEqualTo("ogbomoso");
        assertThat(PlaceKeys.key("  OGBOMOSO ")).isEqualTo("ogbomoso");
        assertThat(PlaceKeys.key("London ,UK")).isEqualTo("london, uk");
        assertThat(PlaceKeys.key("Ijebu-Ode")).isEqualTo("ijebu ode");
        assertThat(PlaceKeys.key("   ")).isNull();
        assertThat(PlaceKeys.key(null)).isNull();
    }

    @Test
    void journeysMergeRepeatedPlacesAndCountRoutes() {
        var k = known(
                place("ogbomoso", 8.13, 4.24, Place.Status.FOUND),
                place("lagos", 6.52, 3.38, Place.Status.FOUND),
                place("london", 51.5, -0.12, Place.Status.FOUND),
                place("atlantis", null, null, Place.Status.NOT_FOUND));
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID(), d = UUID.randomUUID();
        var r = MigrationMap.build(List.of(
                new MigrationMap.PersonIn(a, "Pa", 1, false, "Ogbomoso", "Ògbómọ̀ṣọ́", "Ogbomoso"),   // never moved
                new MigrationMap.PersonIn(b, "Segun", 2, true, "Ogbomoso", "Ogbomoso", "Lagos"),
                new MigrationMap.PersonIn(c, "Tolu", 3, true, "Ogbomoso", "Lagos", "London"),
                new MigrationMap.PersonIn(d, "Ghost", 3, true, null, "Atlantis", "Port Harcourt")), k);

        var pa = r.journeys().stream().filter(j -> j.personId().equals(a)).findFirst().orElseThrow();
        assertThat(pa.stops()).hasSize(1);                                     // same town three times
        var tolu = r.journeys().stream().filter(j -> j.personId().equals(c)).findFirst().orElseThrow();
        assertThat(tolu.stops()).extracting(MigrationMap.JourneyStop::placeKey).containsExactly("ogbomoso", "lagos", "london");

        assertThat(r.routes()).first().satisfies(route -> {
            assertThat(route.fromKey()).isEqualTo("ogbomoso");
            assertThat(route.toKey()).isEqualTo("lagos");
            assertThat(route.people()).isEqualTo(2);
            assertThat(route.generations()).containsExactly(2, 3);
        });
        assertThat(r.pending()).containsExactly("Port Harcourt");
        assertThat(r.notFound()).containsExactly("Atlantis");
        assertThat(r.peopleWithoutPlaces()).isEqualTo(1);

        var ogbomoso = r.places().get(0);
        assertThat(ogbomoso.point().label()).isEqualTo("Ogbomoso, Nigeria");   // town, country
        assertThat(ogbomoso.roots()).isEqualTo(3);
    }

    @Test
    void jobMarksFoundNotFoundAndGivesUpAfterThreeErrors() {
        Geocoder ok = q -> Optional.of(new Geocoder.Result(6.5, 3.4, "Lagos, Nigeria", "ng"));
        Geocoder none = q -> Optional.empty();
        Geocoder broken = q -> { throw new IOException("timeout"); };
        GeoProperties props = new GeoProperties(true, "", null, 0);

        Place p1 = place("lagos", null, null, Place.Status.PENDING);
        new GeocodeJob(null, ok, props, null).lookupOne(p1);
        assertThat(p1.getStatus()).isEqualTo(Place.Status.FOUND);
        assertThat(p1.getLat()).isEqualTo(6.5);

        Place p2 = place("nowhere", null, null, Place.Status.PENDING);
        new GeocodeJob(null, none, props, null).lookupOne(p2);
        assertThat(p2.getStatus()).isEqualTo(Place.Status.NOT_FOUND);

        Place p3 = place("flaky", null, null, Place.Status.PENDING);
        GeocodeJob job = new GeocodeJob(null, broken, props, null);
        job.lookupOne(p3);
        job.lookupOne(p3);
        assertThat(p3.getStatus()).isEqualTo(Place.Status.PENDING);           // retried next run
        job.lookupOne(p3);
        assertThat(p3.getStatus()).isEqualTo(Place.Status.NOT_FOUND);         // gave up after 3
        assertThat(props.batch()).isEqualTo(30);
    }

    @Test
    void parsesNominatimResponses() throws Exception {
        var json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(
                "[{\"lat\":\"8.1337\",\"lon\":\"4.2401\",\"display_name\":\"Ogbomoso, Oyo State, Nigeria\","
                        + "\"address\":{\"country_code\":\"ng\"}}]");
        var r = NominatimGeocoder.parse(json).orElseThrow();
        assertThat(r.lat()).isEqualTo(8.1337);
        assertThat(r.countryCode()).isEqualTo("ng");
        assertThat(NominatimGeocoder.parse(new com.fasterxml.jackson.databind.ObjectMapper().readTree("[]"))).isEmpty();
    }
}
