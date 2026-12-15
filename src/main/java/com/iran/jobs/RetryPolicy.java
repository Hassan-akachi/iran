package com.iran.jobs;

import java.time.Duration;

/** When to try a failed job again (pure, unit tested). */
public final class RetryPolicy {

    private RetryPolicy() {}

    /** After this many failed attempts the job is DEAD (a dead letter) and needs a human. */
    public static final int MAX_ATTEMPTS = 5;

    /** How long a claimed job is reserved. If the server dies mid-job, it runs again after this. */
    public static final Duration LEASE = Duration.ofMinutes(5);

    /** 30 s, 2 min, 8 min, 32 min: exponential, so a provider that is down isn't hammered. */
    public static Duration delayAfter(int attempts) {
        int n = Math.max(1, Math.min(attempts, 6));
        return Duration.ofSeconds(30L << (2 * (n - 1)));
    }

    public static boolean isDead(int attempts) {
        return attempts >= MAX_ATTEMPTS;
    }
}
