package com.iran.kinship;

import com.iran.kinship.KinshipTerms.Lang;
import org.junit.jupiter.api.Test;

import java.util.*;

import static com.iran.kinship.OgunleyeFamily.*;
import static org.assertj.core.api.Assertions.assertThat;

class KinshipTermsTest {

    private final FamilyGraph g = buildWithBirthDates();
    private final KinshipCalculator en = new KinshipCalculator();

    /** "What does FROM call TO in LANG?" */
    private String say(UUID from, UUID to, Lang lang) {
        return say(from, to, lang, Map.of());
    }

    private String say(UUID from, UUID to, Lang lang, Map<String, String> overrides) {
        return KinshipTerms.render(KinshipShape.analyse(g, from, to), lang, en.describe(g, from, to).label(), overrides).text();
    }

    @Test
    void shapeRecordsSideLinkAndAge() {
        KinshipShape ayo = KinshipShape.analyse(g, TOLU, AYO);   // daughter of Tolu's father's younger sister
        assertThat(ayo.kind()).isEqualTo(KinshipShape.Kind.COUSIN);
        assertThat(ayo.side()).isEqualTo(KinshipShape.Side.PATERNAL);
        assertThat(ayo.linkSex()).isEqualTo(com.iran.person.Gender.FEMALE);
        assertThat(ayo.older()).isFalse();
        assertThat(ayo.linkOlder()).isFalse();                   // Bisi is younger than Segun

        KinshipShape twins = KinshipShape.analyse(g, TAIWO, KEHINDE);
        assertThat(twins.older()).isNull();
    }

    @Test
    void siblingsByAgeInYorubaAndHausa() {
        assertThat(say(TOLU, DAMI, Lang.YO)).isEqualTo("àbúrò obìnrin");
        assertThat(say(DAMI, TOLU, Lang.YO)).isEqualTo("ẹ̀gbọ́n ọkùnrin");
        assertThat(say(TOLU, DAMI, Lang.HA)).isEqualTo("ƙanwa");
        assertThat(say(DAMI, TOLU, Lang.HA)).isEqualTo("yaya");
        assertThat(say(TAIWO, KEHINDE, Lang.YO)).isEqualTo("ọmọ ìyá");   // twins: no elder by date
        assertThat(say(TOLU, DAMI, Lang.IG)).isEqualTo("nwanne nwaanyị");
        assertThat(say(TOLU, DAMI, Lang.FR)).isEqualTo("sœur");
        assertThat(say(TOLU, DAMI, Lang.AR)).isEqualTo("أخت");
        assertThat(say(TOLU, DAMI, Lang.EN)).isEqualTo("sister");
    }

    @Test
    void auntsAndUnclesBySideAndAge() {
        assertThat(say(TOLU, BISI, Lang.YO)).isEqualTo("àbúrò bàbá");     // father's younger sister
        assertThat(say(TOLU, BISI, Lang.AR)).isEqualTo("عمة");
        assertThat(say(TOLU, TUNDE, Lang.AR)).isEqualTo("عم");
        assertThat(say(TOLU, BISI, Lang.HA)).isEqualTo("gwaggo");
        assertThat(say(TOLU, TUNDE, Lang.HA)).isEqualTo("baffa");
        assertThat(say(AYO, SEGUN, Lang.HA)).isEqualTo("kawu");           // mother's brother
        assertThat(say(AYO, SEGUN, Lang.AR)).isEqualTo("خال");
        assertThat(say(AYO, SEGUN, Lang.YO)).isEqualTo("ẹ̀gbọ́n ìyá");     // mother's elder brother
        assertThat(say(TOLU, BISI, Lang.IG)).isEqualTo("nwanne nna");
        assertThat(say(TOLU, BISI, Lang.FR)).isEqualTo("tante");
    }

    @Test
    void grandparentsCarryTheSideInArabic() {
        assertThat(say(TOLU, ADEWALE, Lang.AR)).isEqualTo("جد لأب");
        assertThat(say(AYO, ABIKE, Lang.AR)).isEqualTo("جدة لأم");
        assertThat(say(TOLU, ADEWALE, Lang.YO)).isEqualTo("bàbá àgbà");
        assertThat(say(TOLU, ABIKE, Lang.HA)).isEqualTo("kaka");
        assertThat(say(ADEWALE, IRE, Lang.YO)).isEqualTo("ọmọ-ọmọ-ọmọ");
    }

    @Test
    void cousinsAreNamedThroughTheLinkInArabicAndByAgeInYoruba() {
        assertThat(say(TOLU, AYO, Lang.AR)).isEqualTo("بنت عمة");         // father's sister's daughter
        assertThat(say(AYO, TOLU, Lang.AR)).isEqualTo("ابن خال");         // mother's brother's son
        assertThat(say(TOLU, AYO, Lang.YO)).isEqualTo("àbúrò obìnrin");   // younger cousin
        assertThat(say(AYO, TOLU, Lang.YO)).isEqualTo("ẹ̀gbọ́n ọkùnrin");
        assertThat(say(TOLU, AYO, Lang.FR)).isEqualTo("cousine germaine");
        assertThat(say(TOLU, AYO, Lang.IG)).isEqualTo("nwanne nwaanyị");
    }

    @Test
    void niecesAndNephewsThroughTheSibling() {
        assertThat(say(DAMI, IRE, Lang.YO)).isEqualTo("ọmọ ẹ̀gbọ́n");      // her elder brother's child
        assertThat(say(DAMI, IRE, Lang.AR)).isEqualTo("بنت أخ");
        assertThat(say(DAMI, IRE, Lang.IG)).isEqualTo("nwa nwanne");
        assertThat(say(SEGUN, AYO, Lang.IG)).isEqualTo("nwadiana");        // his sister's child
        assertThat(say(SEGUN, AYO, Lang.AR)).isEqualTo("بنت أخت");
        assertThat(say(SEGUN, AYO, Lang.YO)).isEqualTo("ọmọ àbúrò");
    }

    @Test
    void inLaws() {
        assertThat(say(DAMI, YETUNDE, Lang.YO)).isEqualTo("ìyàwó ilé");    // brother's wife
        assertThat(say(DAMI, YETUNDE, Lang.IG)).isEqualTo("nwunye anyị");
        assertThat(say(DAMI, YETUNDE, Lang.AR)).isEqualTo("زوجة الأخ");
        assertThat(say(DAMI, YETUNDE, Lang.FR)).isEqualTo("belle-sœur");
        assertThat(say(YETUNDE, FUNMI, Lang.YO)).isEqualTo("ìyá ọkọ");     // husband's mother
        assertThat(say(YETUNDE, FUNMI, Lang.IG)).isEqualTo("nne ọgọ");
        assertThat(say(YETUNDE, FUNMI, Lang.AR)).isEqualTo("حماة");
        assertThat(say(YETUNDE, DAMI, Lang.YO)).isEqualTo("ẹbí ọkọ");
        assertThat(say(FUNMI, YETUNDE, Lang.YO)).isEqualTo("ìyàwó ọmọ");   // son's wife
        assertThat(say(FUNMI, YETUNDE, Lang.FR)).isEqualTo("belle-fille");
        assertThat(say(ABIKE, KUNLE, Lang.AR)).isEqualTo("صهر");           // daughter's husband
        assertThat(say(ABIKE, KUNLE, Lang.YO)).isEqualTo("àna");
        assertThat(say(TOLU, YETUNDE, Lang.HA)).isEqualTo("mata");
    }

    @Test
    void familyWordsReplaceDefaults() {
        assertThat(say(DAMI, TOLU, Lang.YO, Map.of("elder_brother", "Bròdá"))).isEqualTo("Bròdá");
    }

    @Test
    void everyRuleKeyExistsInItsCatalogue() {
        for (Lang lang : Lang.values()) {
            if (lang == Lang.EN) continue;
            Set<String> keys = new HashSet<>();
            for (KinshipTerms.Entry e : KinshipTerms.catalogue(lang)) assertThat(keys.add(e.key())).as(lang + " " + e.key()).isTrue();
            for (FamilyGraph.Node a : g.nodes()) {
                for (FamilyGraph.Node b : g.nodes()) {
                    String key = KinshipTerms.keyFor(KinshipShape.analyse(g, a.id(), b.id()), lang);
                    if (key != null) assertThat(keys).as(lang + " " + a.name() + "→" + b.name()).contains(key);
                }
            }
        }
    }
}
