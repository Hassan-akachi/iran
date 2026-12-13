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
