package com.iran.memory;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MemoryCursorTest {

    @Test
    void roundTripKeepsMicroseconds() {
        Instant t = Instant.parse("2026-12-06T10:15:30.123456Z");
        UUID id = UUID.randomUUID();
        MemoryCursor.Position p = MemoryCursor.decode(MemoryCursor.encode(t, id));
        assertThat(p.createdAt()).isEqualTo(t);
        assertThat(p.id()).isEqualTo(id);
    }

    @Test
    void rejectsGarbage() {
        assertThatThrownBy(() -> MemoryCursor.decode("not-a-cursor")).isInstanceOf(IllegalArgumentException.class);
    }
}
