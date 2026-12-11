package com.iran.memory;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * Cursor (keyset) pagination, like an Instagram feed.
 *
 * OFFSET pagination ("page 3 = skip 40") has two problems: the database still reads the 40
 * skipped rows, and if someone posts a memory while you scroll, everything shifts and you see
 * duplicates. Instead, the cursor remembers the LAST item you saw (its created_at and id), and
 * the next page is "items older than that". The id breaks ties when two memories share a timestamp.
 *
 * The cursor is opaque to the app: base64 of "2026-12-06T10:15:30.123456Z|<uuid>".
 */
public final class MemoryCursor {

    public record Position(Instant createdAt, UUID id) {}

    private MemoryCursor() {}

    public static String encode(Instant createdAt, UUID id) {
        String raw = createdAt.toString() + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    /** @throws IllegalArgumentException when the cursor was not made by encode() */
    public static Position decode(String cursor) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            int bar = raw.indexOf('|');
            if (bar < 0) throw new IllegalArgumentException("Invalid cursor");
            return new Position(Instant.parse(raw.substring(0, bar)), UUID.fromString(raw.substring(bar + 1)));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid cursor", e);
        }
    }
}
