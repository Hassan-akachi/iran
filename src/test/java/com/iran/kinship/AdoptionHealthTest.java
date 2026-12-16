package com.iran.kinship;

import com.iran.health.HealthRules;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static com.iran.kinship.ComplexFamily.*;
import static org.assertj.core.api.Assertions.assertThat;

/** Inherited risks follow birth links; "close family" for privacy includes whoever raised you. */
class AdoptionHealthTest {

    private final FamilyGraph g = ComplexFamily.build();

    @Test
    void bloodRelativesFollowBirthLinksOnly() {
        Map<UUID, Integer> chiamaka = HealthRules.bloodRelatives(g, CHIAMAKA, 4);
        assertThat(chiamaka).doesNotContainKeys(PA, BUKOLA, SEGUN);   // adopted: not her genes

        Map<UUID, Integer> toyin = HealthRules.bloodRelatives(g, TOYIN, 2);
        assertThat(toyin).containsEntry(KEMI, 1).containsEntry(RASHEED, 1).containsEntry(LANRE, 2)
                .containsEntry(PA, 2).containsEntry(SEYI, 2);
        assertThat(toyin).doesNotContainKey(DAYO);                     // adoptive brother
    }

    @Test
    void closeFamilyIncludesAdoptiveParents() {
        assertThat(HealthRules.closeFamily(g, TOYIN)).contains(FEMI, NGOZI, KEMI, RASHEED, DAYO, LANRE);
    }
}
