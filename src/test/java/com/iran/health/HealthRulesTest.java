package com.iran.health;

import com.iran.health.HealthRules.Viewer;
import com.iran.kinship.FamilyGraph;
import com.iran.member.Role;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static com.iran.kinship.OgunleyeFamily.*;
import static org.assertj.core.api.Assertions.assertThat;

class HealthRulesTest {

    private final FamilyGraph g = build();
    private final UUID toluAccount = UUID.randomUUID();
    private final UUID damiAccount = UUID.randomUUID();
    private final UUID ayoAccount = UUID.randomUUID();
    private final UUID adminAccount = UUID.randomUUID();

    private final Viewer dami = new Viewer(damiAccount, DAMI, Role.VIEWER);     // Tolu's sister
    private final Viewer ayo = new Viewer(ayoAccount, AYO, Role.EDITOR);        // Tolu's cousin
    private final Viewer admin = new Viewer(adminAccount, null, Role.ADMIN);    // no profile claimed

    @Test
    void closeFamilyIsParentsChildrenSiblingsSpousesAndGrandparents() {
        assertThat(HealthRules.closeFamily(g, TOLU))
                .containsExactlyInAnyOrder(TOLU, SEGUN, FUNMI, ADEWALE, ABIKE, DAMI, YETUNDE, IRE, DARA);
        assertThat(HealthRules.closeFamily(g, ADEWALE))
                .containsExactlyInAnyOrder(ADEWALE, ABIKE, SEGUN, BISI, TUNDE, TOLU, DAMI, AYO, TAIWO, KEHINDE);
    }

    @Test
    void visibilityDecidesNotRole() {
        Set<UUID> close = HealthRules.closeFamily(g, TOLU);
        // CLOSE_FAMILY: sister yes, cousin no, admin with no profile no
        assertThat(HealthRules.canSee(Visibility.CLOSE_FAMILY, toluAccount, toluAccount, dami, close)).isTrue();
        assertThat(HealthRules.canSee(Visibility.CLOSE_FAMILY, toluAccount, toluAccount, ayo, close)).isFalse();
        assertThat(HealthRules.canSee(Visibility.CLOSE_FAMILY, toluAccount, toluAccount, admin, close)).isFalse();
        // ONLY_ME: not even the sister
        assertThat(HealthRules.canSee(Visibility.ONLY_ME, toluAccount, toluAccount, dami, close)).isFalse();
        // FAMILY: everyone
        assertThat(HealthRules.canSee(Visibility.FAMILY, toluAccount, toluAccount, ayo, close)).isTrue();
    }

    @Test
    void ownerAndWriterAlwaysSee() {
        Set<UUID> close = HealthRules.closeFamily(g, TOLU);
        Viewer tolu = new Viewer(toluAccount, TOLU, Role.VIEWER);
        assertThat(HealthRules.canSee(Visibility.ONLY_ME, toluAccount, damiAccount, tolu, close)).isTrue();
        assertThat(HealthRules.canSee(Visibility.ONLY_ME, toluAccount, damiAccount, dami, close)).isTrue();
        // An unclaimed profile's ONLY_ME note is visible to its writer only.
        assertThat(HealthRules.canSee(Visibility.ONLY_ME, null, ayoAccount, ayo, close)).isTrue();
        assertThat(HealthRules.canSee(Visibility.ONLY_ME, null, ayoAccount, admin, close)).isFalse();
    }

    @Test
    void addingAndEditing() {
        Viewer tolu = new Viewer(toluAccount, TOLU, Role.VIEWER);
        assertThat(HealthRules.canAdd(toluAccount, tolu)).isTrue();          // own profile, even as VIEWER
        assertThat(HealthRules.canAdd(toluAccount, admin)).isFalse();        // someone else's claimed profile
        assertThat(HealthRules.canAdd(null, ayo)).isTrue();                  // late grandparent, contributor+
        assertThat(HealthRules.canAdd(null, dami)).isFalse();                // VIEWER can't

        assertThat(HealthRules.canEdit(null, damiAccount, ayo)).isTrue();    // editor tidies an unclaimed profile
        assertThat(HealthRules.canEdit(toluAccount, damiAccount, ayo)).isFalse();
        assertThat(HealthRules.canEdit(toluAccount, damiAccount, dami)).isTrue(); // writer
    }

    @Test
    void bloodRelativesByDegreeLeaveOutInLaws() {
        var rel = HealthRules.bloodRelatives(g, TOLU, 4);
        assertThat(rel).containsEntry(SEGUN, 1).containsEntry(ADEWALE, 2).containsEntry(DAMI, 2)
                .containsEntry(TUNDE, 3).containsEntry(AYO, 4).containsEntry(IRE, 1);
        assertThat(rel).doesNotContainKeys(TOLU, YETUNDE, KUNLE);
        assertThat(HealthRules.bloodRelatives(g, TOLU, 1).keySet()).containsExactlyInAnyOrder(SEGUN, FUNMI, IRE, DARA);
    }
}
