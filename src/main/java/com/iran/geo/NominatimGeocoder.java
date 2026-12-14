package com.iran.geo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

/**
 * OpenStreetMap's Nominatim. Its usage policy: at most 1 request per second, a User-Agent that
 * identifies the app, and cache the results. The job enforces the rate; the places table is the cache.
 */
@Component
public class NominatimGeocoder implements Geocoder {

    private final GeoProperties props;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public NominatimGeocoder(GeoProperties props, ObjectMapper json) {
        this.props = props;
        this.json = json;
    }

    @Override
    public Optional<Result> lookup(String query) throws IOException {
        URI uri = URI.create(props.baseUrl() + "/search?format=jsonv2&limit=1&addressdetails=1&q="
                + URLEncoder.encode(query, StandardCharsets.UTF_8));
        HttpRequest req = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", "Iran-family-app/1.0" + (props.contact().isBlank() ? "" : " (" + props.contact() + ")"))
                .header("Accept-Language", "en")
                .GET().build();
        HttpResponse<String> res;
        try {
            res = http.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        }
        if (res.statusCode() == 429 || res.statusCode() >= 500) throw new IOException("Nominatim HTTP " + res.statusCode());
        if (res.statusCode() != 200) return Optional.empty();
        return parse(json.readTree(res.body()));
    }

    static Optional<Result> parse(JsonNode arr) {
        if (arr == null || !arr.isArray() || arr.isEmpty()) return Optional.empty();
        JsonNode top = arr.get(0);
        try {
            double lat = Double.parseDouble(top.path("lat").asText());
            double lng = Double.parseDouble(top.path("lon").asText());
            String label = top.path("display_name").asText(null);
            if (label != null && label.length() > 200) label = label.substring(0, 200);
            String cc = top.path("address").path("country_code").asText(null);
            return Optional.of(new Result(lat, lng, label, cc == null || cc.length() != 2 ? null : cc));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
