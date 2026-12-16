package com.iran.kinship;

import com.iran.person.Gender;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The hard cases from V17__demo_complex_family.sql, small enough to read:
 *
 *   PA ══ ABIKE (1st wife)        PA ══ MORENIKE (2nd)       PA ══╳══ IYABODE (3rd, divorced 1973) ══ GANIYU
 *        │                              │                          │                                  │
 *      SEGUN (1955)              KEMI ══ RASHEED ══ FUNKE        BUKOLA (1967) ══ CHINEDU            WASIU (1977)
 *                                   │        │        │                   ┆ adopted
 *                         LANRE, TOYIN ┆      SEYI                     CHIAMAKA
 *                                     ┆ adopted by FEMI ══ NGOZI → DAYO      (FEMI = Pa & Morenike's son)
 *
 *   PA ══ AJOKE (4th) → DEJI (1985), younger than his nephew TOLU (1984, Segun's son)
 *   SEGUN's brother TUNDE fostered KAYODE.
 */
public final class ComplexFamily {

    public static final UUID PA = id(1), ABIKE = id(2), MORENIKE = id(3), IYABODE = id(4), AJOKE = id(5),
            SEGUN = id(6), KEMI = id(7), FEMI = id(8), BUKOLA = id(9), DEJI = id(10), TOLU = id(11),
            GANIYU = id(12), WASIU = id(13), RASHEED = id(14), FUNKE = id(15), LANRE = id(16), TOYIN = id(17),
            SEYI = id(18), NGOZI = id(19), DAYO = id(20), CHINEDU = id(21), CHIAMAKA = id(22),
            TUNDE = id(23), KAYODE = id(24), FUNMI = id(25);

    private ComplexFamily() {}

    public static FamilyGraph build() {
        FamilyGraph g = new FamilyGraph();
        person(g, PA, "Pa Adewale", Gender.MALE, 1928);
        person(g, ABIKE, "Mama Abike", Gender.FEMALE, 1933);
        person(g, MORENIKE, "Morenike", Gender.FEMALE, 1940);
        person(g, IYABODE, "Iyabode", Gender.FEMALE, 1945);
        person(g, AJOKE, "Ajoke", Gender.FEMALE, 1958);
        person(g, SEGUN, "Olusegun", Gender.MALE, 1955);
        person(g, FUNMI, "Funmilayo", Gender.FEMALE, 1958);
        person(g, TUNDE, "Babatunde", Gender.MALE, 1963);
        person(g, KEMI, "Kemi", Gender.FEMALE, 1962);
        person(g, FEMI, "Femi", Gender.MALE, 1966);
        person(g, BUKOLA, "Bukola", Gender.FEMALE, 1967);
        person(g, DEJI, "Ayodeji", Gender.MALE, 1985);
        person(g, TOLU, "Tolulope", Gender.MALE, 1984);
        g.addPerson(GANIYU, "Ganiyu", Gender.MALE, null);        // birth date unknown
        person(g, WASIU, "Wasiu", Gender.MALE, 1977);
        person(g, RASHEED, "Rasheed", Gender.MALE, 1959);
        person(g, FUNKE, "Funke", Gender.FEMALE, 1972);
        person(g, LANRE, "Lanre", Gender.MALE, 1987);
        person(g, TOYIN, "Toyin", Gender.FEMALE, 2005);
        person(g, SEYI, "Seyi", Gender.MALE, 2010);
        person(g, NGOZI, "Ngozi", Gender.FEMALE, 1970);
        person(g, DAYO, "Dayo", Gender.MALE, 1998);
        person(g, CHINEDU, "Chinedu", Gender.MALE, 1964);
        person(g, CHIAMAKA, "Chiamaka", Gender.FEMALE, 2001);
        person(g, KAYODE, "Kayode", Gender.MALE, 1999);

        g.addSpouses(PA, ABIKE);
        g.addSpouses(PA, MORENIKE);
        g.addSpouses(PA, IYABODE, true, LocalDate.of(1973, 6, 1));   // divorced
        g.addSpouses(PA, AJOKE);
        g.addSpouses(GANIYU, IYABODE);
        g.addSpouses(SEGUN, FUNMI);
        g.addSpouses(RASHEED, KEMI);
        g.addSpouses(RASHEED, FUNKE);                               // remarried after Kemi died
        g.addSpouses(FEMI, NGOZI);
        g.addSpouses(CHINEDU, BUKOLA);

        birth(g, PA, ABIKE, SEGUN, TUNDE);
        birth(g, PA, MORENIKE, KEMI, FEMI);
        birth(g, PA, IYABODE, BUKOLA);
        birth(g, GANIYU, IYABODE, WASIU);
        birth(g, PA, AJOKE, DEJI);
        birth(g, SEGUN, FUNMI, TOLU);
        birth(g, KEMI, RASHEED, LANRE, TOYIN);
        birth(g, RASHEED, FUNKE, SEYI);
        birth(g, FEMI, NGOZI, DAYO);
        g.addParentOf(FEMI, TOYIN, ParentKind.ADOPTIVE);
        g.addParentOf(NGOZI, TOYIN, ParentKind.ADOPTIVE);
        g.addParentOf(BUKOLA, CHIAMAKA, ParentKind.ADOPTIVE);
        g.addParentOf(CHINEDU, CHIAMAKA, ParentKind.ADOPTIVE);
        g.addParentOf(TUNDE, KAYODE, ParentKind.FOSTER);
        return g;
    }

    private static void person(FamilyGraph g, UUID id, String name, Gender sex, int year) {
        g.addPerson(id, name, sex, LocalDate.of(year, 6, 1));
    }

    private static void birth(FamilyGraph g, UUID a, UUID b, UUID... kids) {
        for (UUID k : kids) {
            g.addParentOf(a, k);
            g.addParentOf(b, k);
        }
    }

    private static UUID id(int n) {
        return UUID.fromString(String.format("c0000000-0000-0000-0000-%012d", n));
    }
}
