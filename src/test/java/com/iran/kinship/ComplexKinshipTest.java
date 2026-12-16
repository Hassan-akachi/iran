package com.iran.kinship;

import com.iran.kinship.KinshipTerms.Lang;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static com.iran.kinship.ComplexFamily.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/** Polygamy, divorce, remarriage, step-families, adoption and fostering. */
class ComplexKinshipTest {

    private final FamilyGraph g = ComplexFamily.build();
    private final KinshipCalculator en = new KinshipCalculator();

    /** "<to> is <from>'s <label>". */
    static Stream<org.junit.jupiter.params.provider.Arguments> cases() {
        return Stream.of(
                arguments(ABIKE, MORENIKE, "co-wife"),
                arguments(SEGUN, MORENIKE, "stepmother"),
                arguments(MORENIKE, SEGUN, "stepson"),
                arguments(SEGUN, FEMI, "half-brother"),
                arguments(FEMI, BUKOLA, "half-sister"),
                arguments(BUKOLA, WASIU, "half-brother"),             // shared mother, different fathers
                arguments(PA, IYABODE, "former wife"),
                arguments(IYABODE, PA, "former husband"),
                arguments(SEGUN, IYABODE, "former stepmother"),        // Segun was born before the divorce
                arguments(MORENIKE, IYABODE, "former co-wife"),
                arguments(BUKOLA, GANIYU, "stepfather"),
                arguments(PA, WASIU, "former wife's son"),            // born after the divorce: never a stepson
                arguments(TOLU, DEJI, "uncle"),                       // younger than Tolu, still his uncle
                arguments(TOYIN, FEMI, "adoptive father"),            // also her birth uncle: adoption is closer
                arguments(FEMI, TOYIN, "adopted daughter"),
                arguments(TOYIN, RASHEED, "father"),
                arguments(TOYIN, LANRE, "brother"),
                arguments(TOYIN, DAYO, "adoptive brother"),
                arguments(TOYIN, FUNKE, "stepmother"),
                arguments(TOYIN, SEYI, "half-brother"),
                arguments(LANRE, FEMI, "uncle"),
                arguments(LANRE, DAYO, "first cousin"),
                arguments(CHIAMAKA, PA, "grandfather (by adoption)"),
                arguments(TOLU, CHIAMAKA, "first cousin (by adoption)"),
                arguments(KAYODE, TUNDE, "foster father"),
                arguments(TUNDE, KAYODE, "foster son"),
                arguments(SEGUN, KAYODE, "nephew (by fostering)"),
                arguments(TOLU, MORENIKE, "grandfather's wife"),
                arguments(NGOZI, MORENIKE, "mother-in-law")
        );
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("cases")
    void namesComplexRelationships(UUID from, UUID to, String expected) {
        assertThat(en.describe(g, from, to).label()).isEqualTo(expected);
    }

    private String say(UUID from, UUID to, Lang lang) {
        return KinshipTerms.render(KinshipShape.analyse(g, from, to), lang, en.describe(g, from, to).label(), Map.of()).text();
    }

    @Test
    void coWivesAndStepRelativesHaveTheirOwnWords() {
        assertThat(say(ABIKE, MORENIKE, Lang.YO)).isEqualTo("orogún");
        assertThat(say(ABIKE, MORENIKE, Lang.HA)).isEqualTo("kishiya");
        assertThat(say(ABIKE, MORENIKE, Lang.AR)).isEqualTo("ضرّة");
        assertThat(say(ABIKE, MORENIKE, Lang.FR)).isEqualTo("coépouse");
        assertThat(say(SEGUN, MORENIKE, Lang.YO)).isEqualTo("ìyàwó bàbá");
        assertThat(say(SEGUN, MORENIKE, Lang.AR)).isEqualTo("زوجة الأب");
        assertThat(say(BUKOLA, GANIYU, Lang.FR)).isEqualTo("beau-père");
        assertThat(say(MORENIKE, SEGUN, Lang.AR)).isEqualTo("ربيب");
    }

    @Test
    void halfSiblingsRememberWhichParentTheyShare() {
        assertThat(KinshipShape.analyse(g, SEGUN, FEMI).side()).isEqualTo(KinshipShape.Side.PATERNAL);
        assertThat(KinshipShape.analyse(g, BUKOLA, WASIU).side()).isEqualTo(KinshipShape.Side.MATERNAL);
        assertThat(say(SEGUN, FEMI, Lang.AR)).isEqualTo("أخ غير شقيق");
    }

    @Test
    void divorceGivesFormerWordsOrFallsBackToEnglish() {
        assertThat(say(PA, IYABODE, Lang.AR)).isEqualTo("طليقة");
        assertThat(say(PA, IYABODE, Lang.FR)).isEqualTo("ex-épouse");
        assertThat(say(PA, IYABODE, Lang.HA)).isEqualTo("tsohuwar mata");
        // No catalogue word means "former stepmother": English rather than a word that sounds current.
        assertThat(say(SEGUN, IYABODE, Lang.YO)).isEqualTo("former stepmother");
    }

    @Test
    void adoptionIsMarkedWhereALanguageHasWords() {
        assertThat(say(TOYIN, FEMI, Lang.FR)).isEqualTo("père adoptif");
        assertThat(say(TOYIN, FEMI, Lang.YO)).isEqualTo("bàbá");          // what she calls him
        assertThat(say(FEMI, TOYIN, Lang.YO)).isEqualTo("ọmọ àgbàtọ́");
        assertThat(KinshipShape.analyse(g, TOYIN, LANRE).bond()).isEqualTo(ParentKind.BIRTH);
        assertThat(KinshipShape.analyse(g, TOYIN, DAYO).bond()).isEqualTo(ParentKind.ADOPTIVE);
    }

    @Test
    void elderAndYoungerFollowBirthDatesNotGenerations() {
        KinshipShape deji = KinshipShape.analyse(g, TOLU, DEJI);
        assertThat(deji.kind()).isEqualTo(KinshipShape.Kind.AUNT_UNCLE);
        assertThat(deji.older()).isFalse();                                // Deji is younger than Tolu
        assertThat(say(TOLU, DEJI, Lang.YO)).isEqualTo("àbúrò bàbá");       // father's younger sibling
    }

    @Test
    void generationsHandleSecondMarriagesAndAdoption() {
        Map<UUID, Integer> gen = g.generations();
        assertThat(gen.get(IYABODE)).isEqualTo(1);
        assertThat(gen.get(GANIYU)).isEqualTo(1);    // married in to someone who also married in
        assertThat(gen.get(RASHEED)).isEqualTo(2);
        assertThat(gen.get(FUNKE)).isEqualTo(2);     // his second wife sits beside him, not at Gen 1
        assertThat(gen.get(TOYIN)).isEqualTo(3);
        assertThat(gen.get(CHIAMAKA)).isEqualTo(3);
        assertThat(gen.get(KAYODE)).isEqualTo(3);
    }

    @Test
    void everyWordTheRulesPickIsInItsCatalogue() {
        for (Lang lang : Lang.values()) {
            java.util.Set<String> keys = new java.util.HashSet<>();
            KinshipTerms.catalogue(lang).forEach(e -> keys.add(e.key()));
            for (FamilyGraph.Node a : g.nodes()) {
                for (FamilyGraph.Node b : g.nodes()) {
                    String key = KinshipTerms.keyFor(KinshipShape.analyse(g, a.id(), b.id()), lang);
                    assertThat(key == null || keys.contains(key)).as(lang + " " + key).isTrue();
                }
            }
        }
    }
}
