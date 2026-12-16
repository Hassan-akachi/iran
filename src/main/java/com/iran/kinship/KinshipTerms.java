package com.iran.kinship;

import com.iran.kinship.KinshipShape.Kind;
import com.iran.kinship.KinshipShape.Side;
import com.iran.person.Gender;

import java.util.*;

/**
 * Relationship words in English, Yorùbá, Igbo, Hausa, French and Arabic.
 *
 * Each language is a catalogue of TERM KEYS ("elder_brother", "paternal_uncle"...) with a
 * default word, plus a rule that picks a key from a {@link KinshipShape}. Families can replace
 * any default (V9: family_kinship_terms), because usage differs between towns and families.
 *
 * The Yorùbá, Igbo and Hausa defaults are a starting point for native speakers to review;
 * every catalogue entry says in English what it means, so an admin can check and edit it.
 * When a language has no word for a shape (e.g. a third cousin), the English label is used.
 */
public final class KinshipTerms {

    public enum Lang {
        EN("English"), YO("Yorùbá"), IG("Igbo"), HA("Hausa"), FR("Français"), AR("العربية");

        public final String label;

        Lang(String label) { this.label = label; }

        public static Lang parse(String code) {
            if (code == null) return EN;
            try {
                return valueOf(code.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return EN;
            }
        }
    }

    /** One editable word: its key, default, and what it means in English. */
    public record Entry(String key, String term, String meaning) {}

    /** The chosen word, its key (null when English was used) and the English label. */
    public record Term(String text, String key, String english) {}

    private KinshipTerms() {}

    /**
     * @param english   the English label from {@link KinshipCalculator} (the fallback)
     * @param overrides the family's own words for this language, by key
     */
    public static Term render(KinshipShape s, Lang lang, String english, Map<String, String> overrides) {
        String key = keyFor(s, lang);
        if (key == null) return new Term(english, null, english);
        String text = overrides.getOrDefault(key, defaults(lang).get(key));
        if (text == null) return new Term(english, null, english);
        return new Term(text, key, english);
    }

    /** The rule's term key for this shape, or null when the language has no word for it. */
    static String keyFor(KinshipShape s, Lang lang) {
        // "Former stepmother", "former sister-in-law": no catalogue word says "former", so the
        // English label is clearer than a word that wrongly sounds current. (Ex-spouses have words.)
        if (s.former() && s.kind() != Kind.SPOUSE) return null;
        return switch (lang) {
            case YO -> yoruba(s);
            case IG -> igbo(s);
            case HA -> hausa(s);
            case FR -> french(s);
            case AR -> arabic(s);
            case EN -> null;
        };
    }

    /** All editable words for a language, in a sensible reading order. */
    public static List<Entry> catalogue(Lang lang) {
        return switch (lang) {
            case YO -> YO_CAT;
            case IG -> IG_CAT;
            case HA -> HA_CAT;
            case FR -> FR_CAT;
            case AR -> AR_CAT;
            case EN -> List.of();
        };
    }

    static Map<String, String> defaults(Lang lang) {
        Map<String, String> m = new HashMap<>();
        for (Entry e : catalogue(lang)) m.put(e.key(), e.term());
        return m;
    }

    private static boolean male(Gender g) { return g == Gender.MALE; }
    private static boolean female(Gender g) { return g == Gender.FEMALE; }

    private static String bySex(Gender g, String m, String f, String n) {
        return male(g) ? m : female(g) ? f : n;
    }

    // ================================================================== Yorùbá
    // Siblings AND cousins are ẹ̀gbọ́n (older) or àbúrò (younger): age matters more than sex.
    // Uncles and aunts are described through the parent: ẹ̀gbọ́n bàbá = father's elder sibling.
    // Women married into the family are ìyàwó ilé to its members.

    private static final List<Entry> YO_CAT = List.of(
            new Entry("father", "bàbá", "father"),
            new Entry("mother", "ìyá", "mother"),
            new Entry("parent", "òbí", "parent"),
            new Entry("son", "ọmọkùnrin", "son"),
            new Entry("daughter", "ọmọbìnrin", "daughter"),
            new Entry("child", "ọmọ", "child"),
            new Entry("elder_brother", "ẹ̀gbọ́n ọkùnrin", "older brother (also an older male cousin)"),
            new Entry("elder_sister", "ẹ̀gbọ́n obìnrin", "older sister (also an older female cousin)"),
            new Entry("younger_brother", "àbúrò ọkùnrin", "younger brother (also a younger male cousin)"),
            new Entry("younger_sister", "àbúrò obìnrin", "younger sister (also a younger female cousin)"),
            new Entry("sibling", "ọmọ ìyá", "brother or sister, age unknown"),
            new Entry("grandfather", "bàbá àgbà", "grandfather"),
            new Entry("grandmother", "ìyá àgbà", "grandmother"),
            new Entry("ancestor_m", "bàbá ńlá", "great-grandfather or earlier forefather"),
            new Entry("ancestor_f", "ìyá ńlá", "great-grandmother or earlier foremother"),
            new Entry("grandchild", "ọmọ-ọmọ", "grandchild"),
            new Entry("great_grandchild", "ọmọ-ọmọ-ọmọ", "great-grandchild"),
            new Entry("descendant", "àtọmọdọ́mọ", "great-great-grandchild or later descendant"),
            new Entry("father_elder_sibling", "ẹ̀gbọ́n bàbá", "father's older brother or sister"),
            new Entry("father_younger_sibling", "àbúrò bàbá", "father's younger brother or sister"),
            new Entry("father_sibling", "ọmọ ìyá bàbá", "father's brother or sister, age unknown"),
            new Entry("mother_elder_sibling", "ẹ̀gbọ́n ìyá", "mother's older brother or sister"),
            new Entry("mother_younger_sibling", "àbúrò ìyá", "mother's younger brother or sister"),
            new Entry("mother_sibling", "ọmọ ìyá ìyá", "mother's brother or sister, age unknown"),
            new Entry("elder_sibling_child", "ọmọ ẹ̀gbọ́n", "child of my older brother or sister"),
            new Entry("younger_sibling_child", "ọmọ àbúrò", "child of my younger brother or sister"),
            new Entry("sibling_child", "ọmọ ọmọ ìyá", "child of my brother or sister"),
            new Entry("husband", "ọkọ", "husband"),
            new Entry("wife", "ìyàwó", "wife"),
            new Entry("spouse", "ọkọ tàbí aya", "spouse"),
            new Entry("wife_of_family", "ìyàwó ilé", "a woman married into the family (brother's, uncle's, cousin's wife)"),
            new Entry("son_wife", "ìyàwó ọmọ", "son's wife"),
            new Entry("husband_father", "bàbá ọkọ", "husband's father"),
            new Entry("husband_mother", "ìyá ọkọ", "husband's mother"),
            new Entry("wife_father", "bàbá ìyàwó", "wife's father"),
            new Entry("wife_mother", "ìyá ìyàwó", "wife's mother"),
            new Entry("husband_relative", "ẹbí ọkọ", "husband's relative"),
            new Entry("wife_relative", "ẹbí ìyàwó", "wife's relative"),
            new Entry("in_law", "àna", "in-law (e.g. daughter's husband, sister's husband)"),
            new Entry("co_wife", "orogún", "co-wife: another wife of the same husband"),
            new Entry("father_wife", "ìyàwó bàbá", "father's wife who is not my mother (stepmother); many families simply say ìyá"),
            new Entry("mother_husband", "ọkọ ìyá", "mother's husband who is not my father (stepfather)"),
            new Entry("husband_child", "ọmọ ọkọ", "husband's child with another wife (stepchild)"),
            new Entry("wife_child", "ọmọ ìyàwó", "wife's child from another marriage (stepchild)"),
            new Entry("former_husband", "ọkọ tẹ́lẹ̀", "former husband (divorced or separated)"),
            new Entry("former_wife", "ìyàwó tẹ́lẹ̀", "former wife (divorced or separated)"),
            new Entry("raised_child", "ọmọ àgbàtọ́", "a child I adopted or raised (fostered), not born to me"),
            new Entry("relative", "ẹbí", "relative"));

    private static String yoruba(KinshipShape s) {
        Gender g = s.sex();
        return switch (s.kind()) {
            case SELF, NOT_RELATED -> null;
            case PARENT -> bySex(g, "father", "mother", "parent");
            case CHILD -> s.nonBirth() ? "raised_child" : bySex(g, "son", "daughter", "child");
            case SIBLING, COUSIN -> {
                if (s.kind() == Kind.COUSIN && s.up() != s.down()) yield "relative";
                if (s.older() == null) yield s.kind() == Kind.SIBLING ? "sibling" : "relative";
                yield s.older() ? bySex(g, "elder_brother", "elder_sister", "elder_brother")
                        : bySex(g, "younger_brother", "younger_sister", "younger_brother");
            }
            case CO_SPOUSE -> female(g) ? "co_wife" : null;
            case STEP_PARENT -> male(s.viaSex()) && female(g) ? "father_wife"
                    : female(s.viaSex()) && male(g) ? "mother_husband" : null;
            case STEP_CHILD -> male(s.viaSex()) ? "husband_child" : female(s.viaSex()) ? "wife_child" : null;
            case STEP_SIBLING -> null;
            case GRANDPARENT -> s.up() == 2 ? bySex(g, "grandfather", "grandmother", "grandfather")
                    : bySex(g, "ancestor_m", "ancestor_f", "ancestor_m");
            case GRANDCHILD -> s.down() == 2 ? "grandchild" : s.down() == 3 ? "great_grandchild" : "descendant";
            case AUNT_UNCLE -> {
                if (s.up() != 2 || s.side() == null) yield "relative";
                String who = s.side() == Side.PATERNAL ? "father" : "mother";
                yield s.linkOlder() == null ? who + "_sibling" : who + (s.linkOlder() ? "_elder_sibling" : "_younger_sibling");
            }
            case NIECE_NEPHEW -> {
                if (s.down() != 2) yield "relative";
                yield s.linkOlder() == null ? "sibling_child" : s.linkOlder() ? "elder_sibling_child" : "younger_sibling_child";
            }
            case SPOUSE -> s.former() ? bySex(g, "former_husband", "former_wife", null) : bySex(g, "husband", "wife", "spouse");
            case SPOUSE_OF_RELATIVE -> {
                if (female(g)) yield s.via().kind() == Kind.CHILD ? "son_wife" : "wife_of_family";
                yield "in_law";
            }
            case RELATIVE_OF_SPOUSE -> {
                boolean viaHusband = male(s.viaSex());
                if (s.via().kind() == Kind.PARENT) {
                    yield viaHusband ? bySex(g, "husband_father", "husband_mother", "in_law")
                            : bySex(g, "wife_father", "wife_mother", "in_law");
                }
                yield viaHusband ? "husband_relative" : female(s.viaSex()) ? "wife_relative" : "in_law";
            }
            case IN_LAW_OTHER -> "in_law";
        };
    }

    // ================================================================== Igbo
    // nwanne covers siblings and cousins. A SISTER's child is nwadiana to her natal family.
    // In-laws are ọgọ; wives married into the kindred are "our wife".

    private static final List<Entry> IG_CAT = List.of(
            new Entry("father", "nna", "father"),
            new Entry("mother", "nne", "mother"),
            new Entry("parent", "nne ma ọ bụ nna", "parent"),
            new Entry("son", "nwa nwoke", "son"),
            new Entry("daughter", "nwa nwaanyị", "daughter"),
            new Entry("child", "nwa", "child"),
            new Entry("brother", "nwanne nwoke", "brother (also a male cousin)"),
            new Entry("sister", "nwanne nwaanyị", "sister (also a female cousin)"),
            new Entry("sibling", "nwanne", "sibling or cousin"),
            new Entry("grandfather", "nna ochie", "grandfather"),
            new Entry("grandmother", "nne ochie", "grandmother"),
            new Entry("grandchild", "nwa nwa", "grandchild"),
            new Entry("father_sibling", "nwanne nna", "father's brother or sister"),
            new Entry("mother_sibling", "nwanne nne", "mother's brother or sister"),
            new Entry("brother_child", "nwa nwanne", "brother's child"),
            new Entry("sister_child", "nwadiana", "sister's child (child of a daughter of the family)"),
            new Entry("husband", "di", "husband"),
            new Entry("wife", "nwunye", "wife"),
            new Entry("wife_of_family", "nwunye anyị", "a woman married into the family (\"our wife\")"),
            new Entry("father_in_law", "nna ọgọ", "father-in-law"),
            new Entry("mother_in_law", "nne ọgọ", "mother-in-law"),
            new Entry("in_law", "ọgọ", "in-law"),
            new Entry("co_wife", "nwunye di", "co-wife: another wife of the same husband"),
            new Entry("father_wife", "nwunye nna", "father's wife who is not my mother (stepmother)"),
            new Entry("mother_husband", "di nne", "mother's husband who is not my father (stepfather)"),
            new Entry("husband_child", "nwa di", "husband's child with another wife (stepchild)"),
            new Entry("wife_child", "nwa nwunye", "wife's child from another marriage (stepchild)"),
            new Entry("raised_child", "nwa nkuchi", "a child I adopted or fostered, not born to me"),
            new Entry("relative", "onye ikwu", "relative"));

    private static String igbo(KinshipShape s) {
        Gender g = s.sex();
        return switch (s.kind()) {
            case SELF, NOT_RELATED -> null;
            case PARENT -> bySex(g, "father", "mother", "parent");
            case CHILD -> s.nonBirth() ? "raised_child" : bySex(g, "son", "daughter", "child");
            case SIBLING -> bySex(g, "brother", "sister", "sibling");
            case COUSIN -> s.up() == s.down() ? bySex(g, "brother", "sister", "sibling") : "relative";
            case CO_SPOUSE -> female(g) ? "co_wife" : null;
            case STEP_PARENT -> male(s.viaSex()) && female(g) ? "father_wife"
                    : female(s.viaSex()) && male(g) ? "mother_husband" : null;
            case STEP_CHILD -> male(s.viaSex()) ? "husband_child" : female(s.viaSex()) ? "wife_child" : null;
            case STEP_SIBLING -> null;
            case GRANDPARENT -> s.up() == 2 ? bySex(g, "grandfather", "grandmother", "relative") : "relative";
            case GRANDCHILD -> s.down() == 2 ? "grandchild" : "relative";
            case AUNT_UNCLE -> s.up() == 2 && s.side() != null
                    ? (s.side() == Side.PATERNAL ? "father_sibling" : "mother_sibling") : "relative";
            case NIECE_NEPHEW -> s.down() == 2 && s.linkSex() != null && s.linkSex() != Gender.UNKNOWN
                    ? (female(s.linkSex()) ? "sister_child" : "brother_child") : "relative";
            case SPOUSE -> s.former() ? null : bySex(g, "husband", "wife", "relative");
            case SPOUSE_OF_RELATIVE -> female(g) ? "wife_of_family" : "in_law";
            case RELATIVE_OF_SPOUSE -> s.via().kind() == Kind.PARENT
                    ? bySex(g, "father_in_law", "mother_in_law", "in_law") : "in_law";
            case IN_LAW_OTHER -> "in_law";
        };
    }

    // ================================================================== Hausa
    // Elder siblings are yaya; younger are ƙane (m) / ƙanwa (f). Father's brother baffa, father's
    // sister gwaggo, mother's brother kawu, mother's sister inna. Grandparents kaka, grandchildren jika.

    private static final List<Entry> HA_CAT = List.of(
            new Entry("father", "uba", "father"),
            new Entry("mother", "uwa", "mother"),
            new Entry("parent", "mahaifi", "parent"),
            new Entry("son", "ɗa", "son"),
            new Entry("daughter", "ʼya", "daughter"),
            new Entry("child", "ɗa", "child"),
            new Entry("elder_sibling", "yaya", "older brother or sister (also an older cousin)"),
            new Entry("younger_brother", "ƙane", "younger brother (also a younger male cousin)"),
            new Entry("younger_sister", "ƙanwa", "younger sister (also a younger female cousin)"),
            new Entry("brother", "ɗanʼuwa", "brother or male cousin, age unknown"),
            new Entry("sister", "ʼyarʼuwa", "sister or female cousin, age unknown"),
            new Entry("grandparent", "kaka", "grandparent"),
            new Entry("grandchild", "jika", "grandchild"),
            new Entry("father_brother", "baffa", "father's brother"),
            new Entry("father_sister", "gwaggo", "father's sister"),
            new Entry("mother_brother", "kawu", "mother's brother"),
            new Entry("mother_sister", "inna", "mother's sister"),
            new Entry("sibling_son", "ɗan ɗanʼuwa", "brother's or sister's son"),
            new Entry("sibling_daughter", "ʼyar ɗanʼuwa", "brother's or sister's daughter"),
            new Entry("husband", "miji", "husband"),
            new Entry("wife", "mata", "wife"),
            new Entry("in_law_m", "suruki", "male in-law"),
            new Entry("in_law_f", "surukuwa", "female in-law"),
            new Entry("co_wife", "kishiya", "co-wife: another wife of the same husband"),
            new Entry("father_wife", "matar uba", "father's wife who is not my mother (stepmother)"),
            new Entry("mother_husband", "mijin uwa", "mother's husband who is not my father (stepfather)"),
            new Entry("stepchild", "agola", "stepchild: my spouse's child from another marriage"),
            new Entry("former_husband", "tsohon miji", "former husband (divorced or separated)"),
            new Entry("former_wife", "tsohuwar mata", "former wife (divorced or separated)"),
            new Entry("raised_son", "ɗan riƙo", "a son I adopted or fostered, not born to me"),
            new Entry("raised_daughter", "ʼyar riƙo", "a daughter I adopted or fostered, not born to me"),
            new Entry("relative", "dangi", "relative"));

    private static String hausa(KinshipShape s) {
        Gender g = s.sex();
        return switch (s.kind()) {
            case SELF, NOT_RELATED -> null;
            case PARENT -> bySex(g, "father", "mother", "parent");
            case CHILD -> s.nonBirth() ? bySex(g, "raised_son", "raised_daughter", "raised_son") : bySex(g, "son", "daughter", "child");
            case CO_SPOUSE -> female(g) ? "co_wife" : null;
            case STEP_PARENT -> male(s.viaSex()) && female(g) ? "father_wife"
                    : female(s.viaSex()) && male(g) ? "mother_husband" : null;
            case STEP_CHILD -> "stepchild";
            case STEP_SIBLING -> null;
            case SIBLING, COUSIN -> {
                if (s.kind() == Kind.COUSIN && s.up() != s.down()) yield "relative";
                if (s.older() == null) yield bySex(g, "brother", "sister", "relative");
                yield s.older() ? "elder_sibling" : bySex(g, "younger_brother", "younger_sister", "relative");
            }
            case GRANDPARENT -> "grandparent";
            case GRANDCHILD -> "grandchild";
            case AUNT_UNCLE -> {
                if (s.up() != 2 || s.side() == null || g == Gender.UNKNOWN) yield "relative";
                yield s.side() == Side.PATERNAL ? bySex(g, "father_brother", "father_sister", "relative")
                        : bySex(g, "mother_brother", "mother_sister", "relative");
            }
            case NIECE_NEPHEW -> s.down() == 2 ? bySex(g, "sibling_son", "sibling_daughter", "relative") : "relative";
            case SPOUSE -> s.former() ? bySex(g, "former_husband", "former_wife", null) : bySex(g, "husband", "wife", "relative");
            case SPOUSE_OF_RELATIVE, RELATIVE_OF_SPOUSE, IN_LAW_OTHER -> bySex(g, "in_law_m", "in_law_f", "in_law_m");
        };
    }

    // ================================================================== Français

    private static final List<Entry> FR_CAT = List.of(
            new Entry("father", "père", "father"), new Entry("mother", "mère", "mother"),
            new Entry("parent", "parent", "parent"),
            new Entry("son", "fils", "son"), new Entry("daughter", "fille", "daughter"), new Entry("child", "enfant", "child"),
            new Entry("brother", "frère", "brother"), new Entry("sister", "sœur", "sister"),
            new Entry("half_brother", "demi-frère", "half-brother"), new Entry("half_sister", "demi-sœur", "half-sister"),
            new Entry("grandfather", "grand-père", "grandfather"), new Entry("grandmother", "grand-mère", "grandmother"),
            new Entry("great_grandfather", "arrière-grand-père", "great-grandfather"),
            new Entry("great_grandmother", "arrière-grand-mère", "great-grandmother"),
            new Entry("grandson", "petit-fils", "grandson"), new Entry("granddaughter", "petite-fille", "granddaughter"),
            new Entry("great_grandson", "arrière-petit-fils", "great-grandson"),
            new Entry("great_granddaughter", "arrière-petite-fille", "great-granddaughter"),
            new Entry("uncle", "oncle", "uncle"), new Entry("aunt", "tante", "aunt"),
            new Entry("great_uncle", "grand-oncle", "great-uncle"), new Entry("great_aunt", "grand-tante", "great-aunt"),
            new Entry("nephew", "neveu", "nephew"), new Entry("niece", "nièce", "niece"),
            new Entry("cousin_m", "cousin germain", "first cousin (male)"),
            new Entry("cousin_f", "cousine germaine", "first cousin (female)"),
            new Entry("second_cousin_m", "cousin issu de germain", "second cousin (male)"),
            new Entry("second_cousin_f", "cousine issue de germain", "second cousin (female)"),
            new Entry("husband", "mari", "husband"), new Entry("wife", "épouse", "wife"),
            new Entry("father_in_law", "beau-père", "father-in-law"), new Entry("mother_in_law", "belle-mère", "mother-in-law"),
            new Entry("son_in_law", "gendre", "son-in-law"), new Entry("daughter_in_law", "belle-fille", "daughter-in-law"),
            new Entry("brother_in_law", "beau-frère", "brother-in-law"), new Entry("sister_in_law", "belle-sœur", "sister-in-law"),
            new Entry("co_wife", "coépouse", "co-wife"),
            new Entry("stepfather", "beau-père", "stepfather (mother's husband)"),
            new Entry("stepmother", "belle-mère", "stepmother (father's wife)"),
            new Entry("stepson", "beau-fils", "stepson"), new Entry("stepdaughter", "belle-fille", "stepdaughter"),
            new Entry("stepbrother", "quasi-frère", "stepbrother"), new Entry("stepsister", "quasi-sœur", "stepsister"),
            new Entry("ex_husband", "ex-mari", "former husband"), new Entry("ex_wife", "ex-épouse", "former wife"),
            new Entry("adoptive_father", "père adoptif", "adoptive father"), new Entry("adoptive_mother", "mère adoptive", "adoptive mother"),
            new Entry("adopted_son", "fils adoptif", "adopted son"), new Entry("adopted_daughter", "fille adoptive", "adopted daughter"),
            new Entry("foster_father", "père d'accueil", "foster father"), new Entry("foster_mother", "mère d'accueil", "foster mother"),
            new Entry("foster_child", "enfant accueilli", "foster child"),
            new Entry("relative_m", "parent éloigné", "distant relative (male)"),
            new Entry("relative_f", "parente éloignée", "distant relative (female)"));

    private static String french(KinshipShape s) {
        Gender g = s.sex();
        String far = bySex(g, "relative_m", "relative_f", "relative_m");
        return switch (s.kind()) {
            case SELF, NOT_RELATED -> null;
            case PARENT -> switch (s.bond()) {
                case BIRTH -> bySex(g, "father", "mother", "parent");
                case ADOPTIVE -> bySex(g, "adoptive_father", "adoptive_mother", null);
                case FOSTER -> bySex(g, "foster_father", "foster_mother", null);
            };
            case CHILD -> switch (s.bond()) {
                case BIRTH -> bySex(g, "son", "daughter", "child");
                case ADOPTIVE -> bySex(g, "adopted_son", "adopted_daughter", null);
                case FOSTER -> "foster_child";
            };
            case SIBLING -> s.nonBirth() ? null
                    : s.half() ? bySex(g, "half_brother", "half_sister", null) : bySex(g, "brother", "sister", null);
            case CO_SPOUSE -> female(g) ? "co_wife" : null;
            case STEP_PARENT -> bySex(g, "stepfather", "stepmother", null);
            case STEP_CHILD -> bySex(g, "stepson", "stepdaughter", null);
            case STEP_SIBLING -> bySex(g, "stepbrother", "stepsister", null);
            case GRANDPARENT -> s.up() == 2 ? bySex(g, "grandfather", "grandmother", null)
                    : s.up() == 3 ? bySex(g, "great_grandfather", "great_grandmother", null) : null;
            case GRANDCHILD -> s.down() == 2 ? bySex(g, "grandson", "granddaughter", null)
                    : s.down() == 3 ? bySex(g, "great_grandson", "great_granddaughter", null) : null;
            case AUNT_UNCLE -> s.up() == 2 ? bySex(g, "uncle", "aunt", null)
                    : s.up() == 3 ? bySex(g, "great_uncle", "great_aunt", null) : far;
            case NIECE_NEPHEW -> s.down() == 2 ? bySex(g, "nephew", "niece", null) : far;
            case COUSIN -> s.up() == 2 && s.down() == 2 ? bySex(g, "cousin_m", "cousin_f", "cousin_m")
                    : s.up() == 3 && s.down() == 3 ? bySex(g, "second_cousin_m", "second_cousin_f", "second_cousin_m") : far;
            case SPOUSE -> s.former() ? bySex(g, "ex_husband", "ex_wife", null) : bySex(g, "husband", "wife", null);
            case SPOUSE_OF_RELATIVE -> switch (s.via().kind()) {
                case CHILD -> bySex(g, "son_in_law", "daughter_in_law", null);
                case SIBLING -> bySex(g, "brother_in_law", "sister_in_law", null);
                default -> null; // "aunt's husband": English is clearer
            };
            case RELATIVE_OF_SPOUSE -> switch (s.via().kind()) {
                case PARENT -> bySex(g, "father_in_law", "mother_in_law", null);
                case SIBLING -> bySex(g, "brother_in_law", "sister_in_law", null);
                default -> null;
            };
            case IN_LAW_OTHER -> far;
        };
    }

    // ================================================================== العربية
    // Arabic separates the father's side (عم، عمة) from the mother's (خال، خالة), and names
    // cousins and nephews through the linking relative: ابن عم، بنت خالة، ابن أخت.

    private static final List<Entry> AR_CAT = List.of(
            new Entry("father", "أب", "father"), new Entry("mother", "أم", "mother"), new Entry("parent", "والد", "parent"),
            new Entry("son", "ابن", "son"), new Entry("daughter", "ابنة", "daughter"), new Entry("child", "ولد", "child"),
            new Entry("brother", "أخ", "brother"), new Entry("sister", "أخت", "sister"),
            new Entry("half_brother", "أخ غير شقيق", "half-brother"), new Entry("half_sister", "أخت غير شقيقة", "half-sister"),
            new Entry("grandfather", "جد", "grandfather"), new Entry("grandmother", "جدة", "grandmother"),
            new Entry("paternal_grandfather", "جد لأب", "father's father"), new Entry("maternal_grandfather", "جد لأم", "mother's father"),
            new Entry("paternal_grandmother", "جدة لأب", "father's mother"), new Entry("maternal_grandmother", "جدة لأم", "mother's mother"),
            new Entry("ancestor_m", "جد أعلى", "great-grandfather or earlier"), new Entry("ancestor_f", "جدة عليا", "great-grandmother or earlier"),
            new Entry("grandson", "حفيد", "grandson"), new Entry("granddaughter", "حفيدة", "granddaughter"),
            new Entry("paternal_uncle", "عم", "father's brother"), new Entry("paternal_aunt", "عمة", "father's sister"),
            new Entry("maternal_uncle", "خال", "mother's brother"), new Entry("maternal_aunt", "خالة", "mother's sister"),
            new Entry("brother_son", "ابن أخ", "brother's son"), new Entry("brother_daughter", "بنت أخ", "brother's daughter"),
            new Entry("sister_son", "ابن أخت", "sister's son"), new Entry("sister_daughter", "بنت أخت", "sister's daughter"),
            new Entry("son_of_paternal_uncle", "ابن عم", "son of father's brother"),
            new Entry("daughter_of_paternal_uncle", "بنت عم", "daughter of father's brother"),
            new Entry("son_of_paternal_aunt", "ابن عمة", "son of father's sister"),
            new Entry("daughter_of_paternal_aunt", "بنت عمة", "daughter of father's sister"),
            new Entry("son_of_maternal_uncle", "ابن خال", "son of mother's brother"),
            new Entry("daughter_of_maternal_uncle", "بنت خال", "daughter of mother's brother"),
            new Entry("son_of_maternal_aunt", "ابن خالة", "son of mother's sister"),
            new Entry("daughter_of_maternal_aunt", "بنت خالة", "daughter of mother's sister"),
            new Entry("husband", "زوج", "husband"), new Entry("wife", "زوجة", "wife"),
            new Entry("father_in_law", "حمو", "father-in-law"), new Entry("mother_in_law", "حماة", "mother-in-law"),
            new Entry("son_in_law", "صهر", "son-in-law"), new Entry("daughter_in_law", "كنّة", "daughter-in-law"),
            new Entry("brother_wife", "زوجة الأخ", "brother's wife"), new Entry("sister_husband", "زوج الأخت", "sister's husband"),
            new Entry("in_law_m", "نسيب", "male in-law"), new Entry("in_law_f", "نسيبة", "female in-law"),
            new Entry("co_wife", "ضرّة", "co-wife"),
            new Entry("stepfather", "زوج الأم", "stepfather (mother's husband)"),
            new Entry("stepmother", "زوجة الأب", "stepmother (father's wife)"),
            new Entry("stepson", "ربيب", "stepson"), new Entry("stepdaughter", "ربيبة", "stepdaughter"),
            new Entry("ex_husband", "طليق", "former husband"), new Entry("ex_wife", "طليقة", "former wife"),
            new Entry("adoptive_father", "أب بالتبني", "adoptive father"), new Entry("adoptive_mother", "أم بالتبني", "adoptive mother"),
            new Entry("adopted_son", "ابن بالتبني", "adopted son"), new Entry("adopted_daughter", "ابنة بالتبني", "adopted daughter"),
            new Entry("foster_father", "كافل", "foster father or guardian (kafala)"),
            new Entry("foster_mother", "كافلة", "foster mother or guardian (kafala)"),
            new Entry("foster_son", "مكفول", "foster son (under kafala)"), new Entry("foster_daughter", "مكفولة", "foster daughter (under kafala)"),
            new Entry("relative_m", "قريب", "relative (male)"), new Entry("relative_f", "قريبة", "relative (female)"));

    private static String arabic(KinshipShape s) {
        Gender g = s.sex();
        String rel = bySex(g, "relative_m", "relative_f", "relative_m");
        boolean paternal = s.side() == Side.PATERNAL;
        return switch (s.kind()) {
            case SELF, NOT_RELATED -> null;
            case PARENT -> switch (s.bond()) {
                case BIRTH -> bySex(g, "father", "mother", "parent");
                case ADOPTIVE -> bySex(g, "adoptive_father", "adoptive_mother", rel);
                case FOSTER -> bySex(g, "foster_father", "foster_mother", rel);
            };
            case CHILD -> switch (s.bond()) {
                case BIRTH -> bySex(g, "son", "daughter", "child");
                case ADOPTIVE -> bySex(g, "adopted_son", "adopted_daughter", rel);
                case FOSTER -> bySex(g, "foster_son", "foster_daughter", rel);
            };
            case SIBLING -> s.nonBirth() ? null
                    : s.half() ? bySex(g, "half_brother", "half_sister", rel) : bySex(g, "brother", "sister", rel);
            case CO_SPOUSE -> female(g) ? "co_wife" : null;
            case STEP_PARENT -> bySex(g, "stepfather", "stepmother", rel);
            case STEP_CHILD -> bySex(g, "stepson", "stepdaughter", rel);
            case STEP_SIBLING -> null;
            case GRANDPARENT -> {
                if (s.up() > 2) yield bySex(g, "ancestor_m", "ancestor_f", rel);
                if (s.side() == null) yield bySex(g, "grandfather", "grandmother", rel);
                yield paternal ? bySex(g, "paternal_grandfather", "paternal_grandmother", rel)
                        : bySex(g, "maternal_grandfather", "maternal_grandmother", rel);
            }
            case GRANDCHILD -> s.down() == 2 ? bySex(g, "grandson", "granddaughter", rel) : rel;
            case AUNT_UNCLE -> {
                if (s.up() != 2 || s.side() == null) yield rel;
                yield paternal ? bySex(g, "paternal_uncle", "paternal_aunt", rel)
                        : bySex(g, "maternal_uncle", "maternal_aunt", rel);
            }
            case NIECE_NEPHEW -> {
                if (s.down() != 2 || s.linkSex() == null || s.linkSex() == Gender.UNKNOWN) yield rel;
                yield male(s.linkSex()) ? bySex(g, "brother_son", "brother_daughter", rel)
                        : bySex(g, "sister_son", "sister_daughter", rel);
            }
            case COUSIN -> {
                if (s.up() != 2 || s.down() != 2 || s.side() == null || s.linkSex() == null || s.linkSex() == Gender.UNKNOWN
                        || g == Gender.UNKNOWN) yield rel;
                String through = (paternal ? (male(s.linkSex()) ? "paternal_uncle" : "paternal_aunt")
                        : (male(s.linkSex()) ? "maternal_uncle" : "maternal_aunt"));
                yield (male(g) ? "son_of_" : "daughter_of_") + through;
            }
            case SPOUSE -> s.former() ? bySex(g, "ex_husband", "ex_wife", rel) : bySex(g, "husband", "wife", rel);
            case SPOUSE_OF_RELATIVE -> switch (s.via().kind()) {
                case CHILD -> bySex(g, "son_in_law", "daughter_in_law", rel);
                case SIBLING -> male(s.viaSex()) && female(g) ? "brother_wife"
                        : female(s.viaSex()) && male(g) ? "sister_husband" : bySex(g, "in_law_m", "in_law_f", rel);
                default -> bySex(g, "in_law_m", "in_law_f", rel);
            };
            case RELATIVE_OF_SPOUSE -> s.via().kind() == Kind.PARENT
                    ? bySex(g, "father_in_law", "mother_in_law", rel) : bySex(g, "in_law_m", "in_law_f", rel);
            case IN_LAW_OTHER -> bySex(g, "in_law_m", "in_law_f", rel);
        };
    }
}
