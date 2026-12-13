package com.iran.health;

import com.iran.health.FamilyPatterns.Seen;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.iran.health.HealthCategory.*;
import static com.iran.kinship.OgunleyeFamily.*;
import static org.assertj.core.api.Assertions.assertThat;

class FamilyPatternsTest {

    @Test
    void groupsByConditionIgnoringCaseAndSkipsNonRelatives() {
        var relatives = HealthRules.bloodRelatives(build(), TOLU, 4);
        var seen = List.of(
                new Seen(ADEWALE, CONDITION, "Hypertension"),
                new Seen(SEGUN, CONDITION, "hypertension "),
                new Seen(TUNDE, CONDITION, "Hypertension"),
                new Seen(ABIKE, CONDITION, "Type 2 diabetes"),
                new Seen(YETUNDE, CONDITION, "Asthma"),          // wife: not blood, ignored
                new Seen(SEGUN, GENOTYPE, "AA"),                 // not a pattern category
                new Seen(TUNDE, CAUSE_OF_DEATH, "Heart attack"));

        var patterns = FamilyPatterns.find(seen, relatives, id -> Map.of(
                ADEWALE, "grandfather", SEGUN, "father", TUNDE, "uncle", ABIKE, "grandmother").get(id));

        assertThat(patterns).extracting(FamilyPatterns.Pattern::condition)
                .containsExactly("Hypertension", "Type 2 diabetes", "Heart attack");
        assertThat(patterns.get(0).relatives()).extracting(FamilyPatterns.Relative::label)
                .containsExactly("father", "grandfather", "uncle"); // closest first
    }
}
