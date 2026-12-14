package com.iran.geo;

import java.util.Optional;

/** Turns a place name into coordinates. One implementation per provider (OpenStreetMap today). */
public interface Geocoder {

    record Result(double lat, double lng, String label, String countryCode) {}

    /**
     * @return the best match, or empty if the provider found nothing
     * @throws java.io.IOException on network or provider errors (the job retries later)
     */
    Optional<Result> lookup(String query) throws java.io.IOException;
}
