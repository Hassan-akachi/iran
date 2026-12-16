package com.iran.memory;

import com.iran.kinship.ComplexFamily;
import com.iran.kinship.FamilyGraph;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static com.iran.kinship.ComplexFamily.*;
import static org.assertj.core.api.Assertions.assertThat;

/** Memory audiences on the complex family (four wives, a divorce, adoption, fostering). */
class AudienceRulesTest {

    private final FamilyGraph g = ComplexFamily.build();

    @Test
    void nuclearIsTheHouseholdCurrentWivesAndChildren() {
        // Pa's divorced wife Iyabode is not in his household any more; his three current wives are.
        assertThat(AudienceRules.members(g, Audience.NUCLEAR, PA))
                .contains(PA, ABIKE, MORENIKE, AJOKE, SEGUN, TUNDE, KEMI, FEMI, BUKOLA, DEJI)
                .doesNotContain(IYABODE, TOLU, WASIU);
        // Femi's household includes Toyin, whom he and Ngozi adopted.
        assertThat(AudienceRules.members(g, Audience.NUCLEAR, FEMI))
                .containsExactlyInAnyOrder(FEMI, NGOZI, DAYO, TOYIN);
    }

    @Test
    void extendedAddsParentsAndSiblings() {
        // Femi: parents Pa and Morenike, full and half siblings, wife Ngozi, children.
        assertThat(AudienceRules.members(g, Audience.EXTENDED, FEMI))
                .contains(FEMI, PA, MORENIKE, KEMI, SEGUN, TUNDE, BUKOLA, DEJI, NGOZI, DAYO, TOYIN)
                .doesNotContain(ABIKE, TOLU, LANRE, RASHEED);
        // A fostered child's extended family includes his foster father.
        assertThat(AudienceRules.members(g, Audience.EXTENDED, KAYODE)).contains(TUNDE);
    }

    @Test
    void anchorsSeenByIsMembersTurnedAround() {
        // The feed filters in SQL with anchorsSeenBy; previews use members. They must agree
        // for every pair of people, or someone would see a memory the preview didn't promise.
        for (Audience type : Set.of(Audience.NUCLEAR, Audience.EXTENDED)) {
            for (FamilyGraph.Node anchor : g.nodes()) {
                Set<UUID> members = AudienceRules.members(g, type, anchor.id());
                for (FamilyGraph.Node viewer : g.nodes()) {
                    boolean inGroup = members.contains(viewer.id());
                    boolean seen = AudienceRules.anchorsSeenBy(g, type, viewer.id()).contains(anchor.id());
                    assertThat(seen).as("%s %s → %s", type, anchor.name(), viewer.name()).isEqualTo(inGroup);
                }
            }
        }
    }

    @Test
    void canSee() {
        UUID writer = UUID.randomUUID(), reader = UUID.randomUUID();
        // The writer always sees their own memory, even with an empty audience.
        assertThat(AudienceRules.canSee(g, Audience.PEOPLE, null, Set.of(), writer, writer, null)).isTrue();
        assertThat(AudienceRules.canSee(g, Audience.FAMILY, null, Set.of(), writer, reader, null)).isTrue();
        // Being tagged is not access: only the chosen people.
        assertThat(AudienceRules.canSee(g, Audience.PEOPLE, null, Set.of(SEGUN), writer, reader, SEGUN)).isTrue();
        assertThat(AudienceRules.canSee(g, Audience.PEOPLE, null, Set.of(SEGUN), writer, reader, TUNDE)).isFalse();
        // No claimed profile → only FAMILY memories.
        assertThat(AudienceRules.canSee(g, Audience.NUCLEAR, PA, Set.of(), writer, reader, null)).isFalse();
        // The anchor was removed from the tree → fail closed.
        assertThat(AudienceRules.canSee(g, Audience.NUCLEAR, null, Set.of(), writer, reader, PA)).isFalse();
        assertThat(AudienceRules.canSee(g, Audience.NUCLEAR, PA, Set.of(), writer, reader, DEJI)).isTrue();
        assertThat(AudienceRules.canSee(g, Audience.NUCLEAR, PA, Set.of(), writer, reader, IYABODE)).isFalse();
    }
}
