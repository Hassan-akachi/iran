package com.iran.relationship;

import com.iran.kinship.ComplexFamily;
import com.iran.kinship.FamilyGraph;
import com.iran.kinship.ParentKind;
import com.iran.person.Gender;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static com.iran.kinship.ComplexFamily.*;
import static org.assertj.core.api.Assertions.assertThat;

class RelationshipRulesTest {

    private final FamilyGraph g = ComplexFamily.build();

    @Test
    void aChildCanHaveTwoBirthAndTwoAdoptiveParents() {
        UUID aunt = UUID.randomUUID();
        g.addPerson(aunt, "Aunt", Gender.FEMALE);
        assertThat(RelationshipRules.checkParent(g, aunt, TOYIN, ParentKind.BIRTH, null))
                .startsWith("This person already has two birth parents");
        assertThat(RelationshipRules.checkParent(g, aunt, TOYIN, ParentKind.ADOPTIVE, null))
                .isEqualTo("This person already has two adoptive parents");
        assertThat(RelationshipRules.checkParent(g, aunt, TOYIN, ParentKind.FOSTER, null)).isNull();
        assertThat(RelationshipRules.checkParent(g, FEMI, TOYIN, ParentKind.FOSTER, null))
                .isEqualTo("This parent link already exists");
    }

    @Test
    void aManMayHaveSeveralWivesButNotTwiceTheSameOne() {
        UUID fifth = UUID.randomUUID();
        g.addPerson(fifth, "Fifth", Gender.FEMALE);
        assertThat(RelationshipRules.checkSpouse(g, PA, fifth, null)).isNull();
        assertThat(RelationshipRules.checkSpouse(g, PA, MORENIKE, null)).isEqualTo("These two are already married");
        assertThat(RelationshipRules.checkSpouse(g, PA, TOLU, null)).isEqualTo("A parent or grandparent can't also be a spouse");
    }

    @Test
    void kindsAndReasonsBelongToTheRightLinkType() {
        UUID baby = UUID.randomUUID();
        g.addPerson(baby, "Baby", Gender.UNKNOWN);
        assertThat(RelationshipRules.checkParent(g, DAYO, baby, ParentKind.BIRTH, EndReason.DIVORCED))
                .isEqualTo("Only a marriage can have an end reason");
        assertThat(RelationshipRules.checkSpouse(g, DAYO, baby, ParentKind.BIRTH))
                .isEqualTo("Only a parent link can have a parent kind");
        assertThat(RelationshipRules.checkDates(LocalDate.of(2020, 1, 1), LocalDate.of(2019, 1, 1)))
                .isEqualTo("End date cannot be before start date");
        assertThat(EndReason.WIDOWED.former()).isFalse();
        assertThat(EndReason.DIVORCED.former()).isTrue();
    }
}
