package com.iran.invite;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InviteCodesTest {

    @RepeatedTest(50)
    void codesAreReadable() {
        assertThat(InviteCodes.generate()).matches("[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}");
    }

    @Test
    void userTypedCodesAreNormalized() {
        assertThat(InviteCodes.normalize(" k7mq4xpa ")).isEqualTo("K7MQ-4XPA");
        assertThat(InviteCodes.normalize("K7MQ-4XPA")).isEqualTo("K7MQ-4XPA");
        assertThat(InviteCodes.normalize("k7mq 4xpa")).isEqualTo("K7MQ-4XPA");
    }
}
