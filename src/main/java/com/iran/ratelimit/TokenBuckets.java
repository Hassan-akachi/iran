package com.iran.ratelimit;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Token buckets, one per key (e.g. "login:203.0.113.9"). Pure Java, so it is unit tested
 * with a fake clock.
 *
 * A bucket holds up to {@code capacity} tokens and refills continuously at
 * {@code capacity / period}. Each request takes one token; an empty bucket means "slow down".
 * Unlike a fixed window ("10 per minute, reset on the minute"), this never allows a burst of
 * 2× at the boundary, and it needs only two numbers per key.
 *
 * In-memory, so limits are per instance: fine for one Render instance. With several
 * instances the same algorithm moves to Redis (a Lua script doing the same arithmetic).
 */
public final class TokenBuckets {

    /** How many tokens a key may hold, and how long a full refill takes. */
    public record Limit(int capacity, long periodNanos) {
        double perNano() { return (double) capacity / periodNanos; }
    }

    /** allowed, plus how long to wait before trying again (0 when allowed). */
    public record Decision(boolean allowed, long retryAfterSeconds, int remaining) {}

    private static final class Bucket {
        double tokens;
        long updated;
        Bucket(double tokens, long updated) { this.tokens = tokens; this.updated = updated; }
    }

    /** Above this many keys, full (idle) buckets are dropped: they hold no information. */
    static final int MAX_KEYS = 20_000;

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final LongSupplier clock;

    public TokenBuckets(LongSupplier nanoClock) {
        this.clock = nanoClock;
    }

    public TokenBuckets() {
        this(System::nanoTime);
    }

    public Decision take(String key, Limit limit) {
        long now = clock.getAsLong();
        if (buckets.size() > MAX_KEYS) sweep(limit, now);
        Bucket b = buckets.computeIfAbsent(key, k -> new Bucket(limit.capacity(), now));
        synchronized (b) {
            b.tokens = Math.min(limit.capacity(), b.tokens + (now - b.updated) * limit.perNano());
            b.updated = now;
            if (b.tokens >= 1) {
                b.tokens -= 1;
                return new Decision(true, 0, (int) Math.floor(b.tokens));
            }
            long waitNanos = (long) Math.ceil((1 - b.tokens) / limit.perNano());
            return new Decision(false, Math.max(1, (waitNanos + 999_999_999L) / 1_000_000_000L), 0);
        }
    }

    int size() {
        return buckets.size();
    }

    /** Drop buckets that would be full by now: forgetting them changes nothing. */
    private void sweep(Limit limit, long now) {
        for (Iterator<Bucket> it = buckets.values().iterator(); it.hasNext(); ) {
            Bucket b = it.next();
            if (b.tokens + (now - b.updated) * limit.perNano() >= limit.capacity()) it.remove();
        }
    }
}
