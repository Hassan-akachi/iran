package com.iran.kinship;

import com.iran.person.Gender;

import java.util.UUID;

/** The demo family from V2__seed_demo_family.sql, built in memory for tests. */
public final class OgunleyeFamily {

    public static final UUID ADEWALE = id(1), ABIKE = id(2), SEGUN = id(3), FUNMI = id(4), BISI = id(5),
            KUNLE = id(6), TUNDE = id(7), TOLU = id(8), YETUNDE = id(9), DAMI = id(10),
            AYO = id(11), TAIWO = id(12), KEHINDE = id(13), IRE = id(14), DARA = id(15);

    private OgunleyeFamily() {}

    public static FamilyGraph build() {
        FamilyGraph g = new FamilyGraph();
        g.addPerson(ADEWALE, "Pa Adewale", Gender.MALE);
        g.addPerson(ABIKE, "Mama Abike", Gender.FEMALE);
        g.addPerson(SEGUN, "Olusegun", Gender.MALE);
        g.addPerson(FUNMI, "Funmilayo", Gender.FEMALE);
        g.addPerson(BISI, "Dr. Olabisi", Gender.FEMALE);
        g.addPerson(KUNLE, "Akinkunle", Gender.MALE);
        g.addPerson(TUNDE, "Babatunde", Gender.MALE);
        g.addPerson(TOLU, "Tolulope", Gender.MALE);
        g.addPerson(YETUNDE, "Yetunde", Gender.FEMALE);
        g.addPerson(DAMI, "Damilola", Gender.FEMALE);
        g.addPerson(AYO, "Ayomide", Gender.FEMALE);
        g.addPerson(TAIWO, "Taiwo", Gender.MALE);
        g.addPerson(KEHINDE, "Kehinde", Gender.FEMALE);
        g.addPerson(IRE, "Ireoluwa", Gender.FEMALE);
        g.addPerson(DARA, "Darasimi", Gender.FEMALE);

        g.addSpouses(ADEWALE, ABIKE);
        g.addSpouses(SEGUN, FUNMI);
        g.addSpouses(KUNLE, BISI);
        g.addSpouses(TOLU, YETUNDE);

        parents(g, ADEWALE, ABIKE, SEGUN, BISI, TUNDE);
        parents(g, SEGUN, FUNMI, TOLU, DAMI);
        parents(g, BISI, KUNLE, AYO, TAIWO, KEHINDE);
        parents(g, TOLU, YETUNDE, IRE, DARA);
        return g;
    }

    /**
     * The same family with birth dates, for elder/younger words: Segun (1965) is older than his
     * sister Bisi (1968) and brother Tunde (1972); Tolu (1990) is older than his sister Dami
     * (1993) and cousin Ayo (1995); Taiwo and Kehinde are twins (no elder/younger by date).
     */
    public static FamilyGraph buildWithBirthDates() {
        FamilyGraph plain = build();
        FamilyGraph g = new FamilyGraph();
        java.util.Map<UUID, java.time.LocalDate> born = java.util.Map.ofEntries(
                java.util.Map.entry(ADEWALE, java.time.LocalDate.of(1938, 4, 2)),
                java.util.Map.entry(ABIKE, java.time.LocalDate.of(1942, 9, 15)),
                java.util.Map.entry(SEGUN, java.time.LocalDate.of(1965, 3, 1)),
                java.util.Map.entry(FUNMI, java.time.LocalDate.of(1967, 7, 20)),
                java.util.Map.entry(BISI, java.time.LocalDate.of(1968, 11, 3)),
                java.util.Map.entry(KUNLE, java.time.LocalDate.of(1966, 1, 9)),
                java.util.Map.entry(TUNDE, java.time.LocalDate.of(1972, 6, 30)),
                java.util.Map.entry(TOLU, java.time.LocalDate.of(1990, 2, 14)),
                java.util.Map.entry(YETUNDE, java.time.LocalDate.of(1991, 8, 8)),
                java.util.Map.entry(DAMI, java.time.LocalDate.of(1993, 5, 21)),
                java.util.Map.entry(AYO, java.time.LocalDate.of(1995, 12, 1)),
                java.util.Map.entry(TAIWO, java.time.LocalDate.of(1998, 5, 5)),
                java.util.Map.entry(KEHINDE, java.time.LocalDate.of(1998, 5, 5)),
                java.util.Map.entry(IRE, java.time.LocalDate.of(2018, 10, 10)),
                java.util.Map.entry(DARA, java.time.LocalDate.of(2021, 1, 25)));
        for (FamilyGraph.Node n : plain.nodes()) g.addPerson(n.id(), n.name(), n.gender(), born.get(n.id()));
        for (FamilyGraph.Node n : plain.nodes()) {
            for (UUID c : plain.childrenOf(n.id())) g.addParentOf(n.id(), c);
            for (UUID sp : plain.spousesOf(n.id())) if (n.id().compareTo(sp) < 0) g.addSpouses(n.id(), sp);
        }
        return g;
    }

    private static void parents(FamilyGraph g, UUID p1, UUID p2, UUID... kids) {
        for (UUID kid : kids) {
            g.addParentOf(p1, kid);
            g.addParentOf(p2, kid);
        }
    }

    private static UUID id(int n) {
        return UUID.fromString(String.format("a0000000-0000-0000-0000-%012d", n));
    }
}
