package com.iran.ratelimit;

import com.iran.ratelimit.TokenBuckets.Limit;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class TokenBucketsTest {

    static final long SECOND = 1_000_000_000L;
    final AtomicLong now = new AtomicLong(0);
    final TokenBuckets buckets = new TokenBuckets(now::get);
    final Limit tenPerMinute = new Limit(10, 60 * SECOND);

    @Test
    void allowsTheCapacityThenRefusesWithRetryAfter() {
        for (int i = 0; i < 10; i++) assertThat(buckets.take("login:1.2.3.4", tenPerMinute).allowed()).isTrue();
        var refused = buckets.take("login:1.2.3.4", tenPerMinute);
        assertThat(refused.allowed()).isFalse();
        assertThat(refused.retryAfterSeconds()).isEqualTo(6); // one token every 6 s
    }

    @Test
    void refillsGraduallyNotAllAtOnce() {
        for (int i = 0; i < 10; i++) buckets.take("k", tenPerMinute);
        now.addAndGet(6 * SECOND);
        assertThat(buckets.take("k", tenPerMinute).allowed()).isTrue();
        assertThat(buckets.take("k", tenPerMinute).allowed()).isFalse();
        now.addAndGet(10 * 60 * SECOND); // long idle: back to full, never above
        int allowed = 0;
        for (int i = 0; i < 20; i++) if (buckets.take("k", tenPerMinute).allowed()) allowed++;
        assertThat(allowed).isEqualTo(10);
    }

    @Test
    void keysAreIndependent() {
        for (int i = 0; i < 10; i++) buckets.take("login:a", tenPerMinute);
        assertThat(buckets.take("login:a", tenPerMinute).allowed()).isFalse();
        assertThat(buckets.take("login:b", tenPerMinute).allowed()).isTrue();
    }

    @Test
    void idleBucketsAreForgottenWhenThereAreTooMany() {
        for (int i = 0; i <= TokenBuckets.MAX_KEYS; i++) buckets.take("ip:" + i, tenPerMinute);
        now.addAndGet(60 * SECOND);
        buckets.take("new", tenPerMinute);
        assertThat(buckets.size()).isLessThan(10);
    }
}
