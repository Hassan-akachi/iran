package com.iran.kinship;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static com.iran.kinship.OgunleyeFamily.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class KinshipCalculatorTest {

    private final FamilyGraph family = OgunleyeFamily.build();
    private final KinshipCalculator calculator = new KinshipCalculator();

    /** Each row reads: "<to> is <from>'s <label>". */
    static Stream<org.junit.jupiter.params.provider.Arguments> cases() {
        return Stream.of(
                arguments(TOLU, SEGUN, "father"),
                arguments(TOLU, FUNMI, "mother"),
                arguments(TOLU, ADEWALE, "grandfather"),
                arguments(IRE, ADEWALE, "great-grandfather"),
                arguments(ADEWALE, IRE, "great-granddaughter"),
                arguments(TOLU, DAMI, "sister"),
                arguments(TAIWO, KEHINDE, "sister"),
                arguments(TOLU, BISI, "aunt"),
                arguments(TOLU, TUNDE, "uncle"),
                arguments(BISI, TOLU, "nephew"),
                arguments(TOLU, AYO, "first cousin"),
                arguments(IRE, AYO, "first cousin once removed"),
                arguments(IRE, BISI, "great-aunt"),
                arguments(TOLU, YETUNDE, "wife"),
                arguments(TOLU, KUNLE, "aunt's husband"),
                arguments(YETUNDE, SEGUN, "father-in-law"),
                arguments(SEGUN, YETUNDE, "daughter-in-law"),
                arguments(YETUNDE, DAMI, "sister-in-law"),
                arguments(DAMI, YETUNDE, "sister-in-law"),
                arguments(FUNMI, BISI, "sister-in-law"),
                arguments(FUNMI, AYO, "husband's niece")
        );
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("cases")
    void labelsRelationships(UUID from, UUID to, String expected) {
        assertThat(calculator.describe(family, from, to).label()).isEqualTo(expected);
    }

    @Test
    void returnsThePathBetweenTwoPeople() {
        KinshipResult result = calculator.describe(family, TOLU, AYO);
        assertThat(result.related()).isTrue();
        // Tolulope → Olusegun → (Pa Adewale or Mama Abike) → Dr. Olabisi → Ayomide
        assertThat(result.pathIds()).hasSize(5).startsWith(TOLU).endsWith(AYO);
    }

    @Test
    void personWithNoLinksIsNotRelated() {
        UUID stranger = UUID.randomUUID();
        family.addPerson(stranger, "Stranger", null);
        KinshipResult result = calculator.describe(family, TOLU, stranger);
        assertThat(result.related()).isFalse();
        assertThat(result.label()).isEqualTo("not related");
    }
}
