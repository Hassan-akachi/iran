package com.iran.kinship;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static com.iran.kinship.OgunleyeFamily.*;
import static org.assertj.core.api.Assertions.assertThat;

class FamilyGraphTest {

    private final FamilyGraph family = OgunleyeFamily.build();

    @Test
    void blocksSomeoneBecomingTheirOwnAncestor() {
        // Ireoluwa cannot be Pa Adewale's parent: he is already her great-grandfather.
        assertThat(family.wouldCreateCycle(IRE, ADEWALE)).isTrue();
        assertThat(family.wouldCreateCycle(TOLU, TOLU)).isTrue();
    }

    @Test
    void allowsNormalParentLinks() {
        UUID newBaby = UUID.randomUUID();
        family.addPerson(newBaby, "New baby", null);
        assertThat(family.wouldCreateCycle(DAMI, newBaby)).isFalse();
    }

    @Test
    void numbersGenerationsAndMarriedInSpousesShareTheirPartnersGeneration() {
        Map<UUID, Integer> gen = family.generations();
        assertThat(gen.get(ADEWALE)).isEqualTo(1);
        assertThat(gen.get(ABIKE)).isEqualTo(1);
        assertThat(gen.get(SEGUN)).isEqualTo(2);
        assertThat(gen.get(FUNMI)).isEqualTo(2);   // married in, no parents recorded
        assertThat(gen.get(KUNLE)).isEqualTo(2);
        assertThat(gen.get(TOLU)).isEqualTo(3);
        assertThat(gen.get(YETUNDE)).isEqualTo(3);
        assertThat(gen.get(IRE)).isEqualTo(4);
    }

    @Test
    void ancestorsAreFoundWithTheirDistance() {
        Map<UUID, Integer> up = family.ancestorsWithDistance(IRE);
        assertThat(up).containsEntry(IRE, 0).containsEntry(TOLU, 1).containsEntry(SEGUN, 2).containsEntry(ADEWALE, 3);
        assertThat(up).doesNotContainKey(BISI);
    }
}
