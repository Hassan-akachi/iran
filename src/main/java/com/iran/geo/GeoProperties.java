package com.iran.geo;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * iran.geo.*
 * @param enabled  turn the background lookups off (tests, or if the provider is down)
 * @param contact  an email in the User-Agent: OpenStreetMap's policy asks for a way to reach you
 * @param baseUrl  Nominatim server (the public one, or your own)
 * @param batch    places looked up per run (one per second)
 */
@ConfigurationProperties(prefix = "iran.geo")
public record GeoProperties(boolean enabled, String contact, String baseUrl, int batch) {

    public GeoProperties {
        if (baseUrl == null || baseUrl.isBlank()) baseUrl = "https://nominatim.openstreetmap.org";
        if (batch <= 0) batch = 30;
        if (contact == null) contact = "";
    }
}
