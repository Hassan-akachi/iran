package com.iran.memory;

import org.junit.jupiter.api.Test;

import static com.iran.member.Role.*;
import static com.iran.memory.MemoryScope.*;
import static org.assertj.core.api.Assertions.assertThat;

class MemoryRulesTest {

    @Test
    void whoCanAddAndEdit() {
        assertThat(MemoryRules.canCreate(VIEWER)).isFalse();
        assertThat(MemoryRules.canCreate(CONTRIBUTOR)).isTrue();
        assertThat(MemoryRules.canEdit(CONTRIBUTOR, true)).isTrue();    // your own memory
        assertThat(MemoryRules.canEdit(CONTRIBUTOR, false)).isFalse();  // someone else's
        assertThat(MemoryRules.canEdit(EDITOR, false)).isTrue();
        assertThat(MemoryRules.canEdit(VIEWER, true)).isFalse();        // demoted to viewer
    }

    @Test
    void scopeRules() {
        assertThat(MemoryRules.validate(PERSONAL, null, 0, 4)).contains("at least one person");
        assertThat(MemoryRules.validate(PERSONAL, null, 2, 4)).isNull();
        assertThat(MemoryRules.validate(GENERATION, null, 0, 4)).contains("needs a generation");
        assertThat(MemoryRules.validate(GENERATION, 5, 0, 4)).contains("between 1 and 4");
        assertThat(MemoryRules.validate(GENERATION, 2, 0, 4)).isNull();
        assertThat(MemoryRules.validate(FAMILY, null, 0, 4)).isNull();
    }
}
