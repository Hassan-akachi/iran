package com.iran.geo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Looks up pending places in the background, one per second (OpenStreetMap's limit), a batch
 * per minute. Network errors leave the place pending for a later run; after 3 failed attempts it
 * is marked NOT_FOUND so one bad name can't block the queue.
 */
@Component
public class GeocodeJob {

    private static final Logger log = LoggerFactory.getLogger(GeocodeJob.class);
    static final int MAX_ATTEMPTS = 3;

    private final PlaceRepository places;
    private final Geocoder geocoder;
    private final GeoProperties props;
    private final TransactionTemplate tx;

    public GeocodeJob(PlaceRepository places, Geocoder geocoder, GeoProperties props, TransactionTemplate tx) {
        this.places = places;
        this.geocoder = geocoder;
        this.props = props;
        this.tx = tx;
    }

    @Scheduled(fixedDelayString = "${iran.geo.every-ms:60000}", initialDelayString = "${iran.geo.first-ms:30000}")
    public void run() {
        if (!props.enabled()) return;
        List<Place> batch = places.pending(PageRequest.of(0, props.batch()));
        int found = 0;
        for (int i = 0; i < batch.size(); i++) {
            if (i > 0) sleep(1100); // never more than one request per second
            Place p = batch.get(i);
            Place.Status before = p.getStatus();
            lookupOne(p);
            if (p.getStatus() == Place.Status.FOUND && before != Place.Status.FOUND) found++;
            tx.executeWithoutResult(s -> places.save(p)); // one short transaction per place
        }
        if (!batch.isEmpty()) log.info("Geocoded {} of {} pending places", found, batch.size());
    }

    void lookupOne(Place p) {
        p.setUpdatedAt(OffsetDateTime.now());
        try {
            var r = geocoder.lookup(p.getQuery());
            if (r.isPresent()) {
                p.setStatus(Place.Status.FOUND);
                p.setLat(r.get().lat());
                p.setLng(r.get().lng());
                p.setLabel(r.get().label());
                p.setCountryCode(r.get().countryCode());
            } else {
                p.setStatus(Place.Status.NOT_FOUND);
            }
        } catch (IOException e) {
            p.setAttempts(p.getAttempts() + 1);
            if (p.getAttempts() >= MAX_ATTEMPTS) p.setStatus(Place.Status.NOT_FOUND);
            log.warn("Geocoding '{}' failed (attempt {}): {}", p.getQuery(), p.getAttempts(), e.getMessage());
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
