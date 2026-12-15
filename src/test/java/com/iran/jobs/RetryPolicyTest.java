package com.iran.jobs;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class RetryPolicyTest {

    @Test
    void backsOffExponentially() {
        assertThat(RetryPolicy.delayAfter(1)).isEqualTo(Duration.ofSeconds(30));
        assertThat(RetryPolicy.delayAfter(2)).isEqualTo(Duration.ofMinutes(2));
        assertThat(RetryPolicy.delayAfter(3)).isEqualTo(Duration.ofMinutes(8));
        assertThat(RetryPolicy.delayAfter(4)).isEqualTo(Duration.ofMinutes(32));
        assertThat(RetryPolicy.delayAfter(50)).isEqualTo(RetryPolicy.delayAfter(6)); // capped
    }

    @Test
    void deadAfterFiveAttempts() {
        assertThat(RetryPolicy.isDead(4)).isFalse();
        assertThat(RetryPolicy.isDead(5)).isTrue();
    }
}
