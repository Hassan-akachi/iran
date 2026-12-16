package com.iran.gedcom;

import com.iran.person.Gender;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GedcomTest {

    @Test
    void onlyExactDaysBecomeDates() {
        assertThat(GedcomDate.exact("12 MAR 1950")).isEqualTo(LocalDate.of(1950, 3, 12));
        assertThat(GedcomDate.exact("12 mar 1950")).isEqualTo(LocalDate.of(1950, 3, 12));
        assertThat(GedcomDate.exact("MAR 1950")).isNull();
        assertThat(GedcomDate.exact("ABT 1950")).isNull();
        assertThat(GedcomDate.exact("31 FEB 1950")).isNull();
        assertThat(GedcomDate.describe("BET 1940 AND 1950")).isEqualTo("between 1940 and 1950");
        assertThat(GedcomDate.format(LocalDate.of(2009, 2, 3))).isEqualTo("3 FEB 2009");
    }

    @Test
    void readsMessyFile() {
        GedcomFile f = GedcomReader.read(SampleGedcom.TEXT);
        assertThat(f.people()).hasSize(4);
        assertThat(f.families()).hasSize(2);
        assertThat(f.warnings()).anyMatch(w -> w.contains("garbage"));

        GedcomFile.Indi pa = f.people().get(0);
        assertThat(pa.given).isEqualTo("Adéwálé Olúṣẹ́gun");
        assertThat(pa.surname).isEqualTo("Ògúnlèyé");
        assertThat(pa.nickname).isEqualTo("Baba Agba");
        assertThat(pa.note).isEqualTo("Taught at the same school for thirty years.\nLoved highlife music.");
        assertThat(f.people().get(1).marriedSurname).isEqualTo("Ògúnlèyé");
        assertThat(f.people().get(1).died).isTrue();
    }

    @Test
    void planMapsPeopleAndKeepsWhatItCannotStore() {
        ImportPlan plan = ImportPlan.of(GedcomReader.read(SampleGedcom.TEXT));
        ImportPlan.NewPerson pa = plan.people().get(0);
        assertThat(pa.firstName()).isEqualTo("Adéwálé");
        assertThat(pa.middleName()).isEqualTo("Olúṣẹ́gun");
        assertThat(pa.preferredName()).isEqualTo("Baba Agba");
        assertThat(pa.birthDate()).isNull();                       // "ABT 1931" is not invented into a date
        assertThat(pa.deathDate()).isEqualTo(LocalDate.of(2009, 2, 3));
        assertThat(pa.living()).isFalse();
        assertThat(pa.biography()).startsWith("Born about 1931.\n\nDied in Lagos.");

        ImportPlan.NewPerson mama = plan.people().get(1);
        assertThat(mama.lastName()).isEqualTo("Ògúnlèyé");
        assertThat(mama.maidenName()).isEqualTo("Adébáyọ̀");
        assertThat(mama.living()).isFalse();                        // DEAT Y without a date
        assertThat(mama.gender()).isEqualTo(Gender.FEMALE);

        assertThat(plan.people().get(3).firstName()).isEqualTo("Unknown");
    }

    @Test
    void planEnforcesTreeRules() {
        ImportPlan plan = ImportPlan.of(GedcomReader.read(SampleGedcom.TEXT));
        // 1 marriage + 2 parents × 2 children; the duplicate CHIL, missing child and cycle are dropped.
        assertThat(plan.links()).filteredOn(l -> l.type() == ImportPlan.LinkType.SPOUSE_OF)
                .singleElement().extracting(ImportPlan.NewLink::startDate).isEqualTo(LocalDate.of(1958, 12, 20));
        assertThat(plan.links()).filteredOn(l -> l.type() == ImportPlan.LinkType.PARENT_OF).hasSize(4);
        assertThat(plan.warnings()).anyMatch(w -> w.contains("missing child @I99@"));
        assertThat(plan.warnings()).anyMatch(w -> w.contains("their own ancestor"));
    }

    @Test
    void exportThenImportGivesTheSameTree() {
        UUID dad = UUID.randomUUID(), mum = UUID.randomUUID(), kid = UUID.randomUUID(), solo = UUID.randomUUID(), kid2 = UUID.randomUUID();
        List<GedcomWriter.Person> people = List.of(
                new GedcomWriter.Person(dad, "Olúṣẹ́gun", null, "Ògúnlèyé", null, "Segun", Gender.MALE,
                        LocalDate.of(1960, 5, 1), null, true, "Abẹ́òkúta", "Engineer", "Line one\n" + "x".repeat(450)),
                new GedcomWriter.Person(mum, "Fúnmi", "Adé", "Ògúnlèyé", "Bánkọ́lé", null, Gender.FEMALE,
                        null, null, false, null, null, null),
                new GedcomWriter.Person(kid, "Tolú", null, "Ògúnlèyé", null, null, Gender.FEMALE,
                        LocalDate.of(1990, 1, 9), null, true, null, null, null),
                new GedcomWriter.Person(solo, "Kúnlé", null, "Àjàyí", null, null, Gender.MALE, null, null, true, null, null, null),
                new GedcomWriter.Person(kid2, "Ìrè", null, "Àjàyí", null, null, Gender.UNKNOWN, null, null, true, null, null, null));
        List<GedcomWriter.Link> links = List.of(
                new GedcomWriter.Link(dad, mum, false, LocalDate.of(1985, 12, 26)),
                new GedcomWriter.Link(dad, kid, true, null),
                new GedcomWriter.Link(mum, kid, true, null),
                new GedcomWriter.Link(solo, kid2, true, null));

        String ged = GedcomWriter.write("Ògúnlèyé", people, links, LocalDate.of(2026, 12, 13));
        assertThat(ged).startsWith("0 HEAD\n").endsWith("0 TRLR\n").contains("1 CHAR UTF-8");
        assertThat(ged.lines()).allMatch(l -> l.length() < 255);
        assertThat(ged).doesNotContain("PHON").doesNotContain("ADDR");

        ImportPlan back = ImportPlan.of(GedcomReader.read(ged));
        assertThat(back.warnings()).isEmpty();
        assertThat(back.people()).extracting(ImportPlan.NewPerson::firstName)
                .containsExactly("Olúṣẹ́gun", "Fúnmi", "Tolú", "Kúnlé", "Ìrè");
        ImportPlan.NewPerson segun = back.people().get(0), funmi = back.people().get(1);
        assertThat(segun.preferredName()).isEqualTo("Segun");
        assertThat(segun.biography()).isEqualTo("Line one\n" + "x".repeat(450));
        assertThat(segun.birthDate()).isEqualTo(LocalDate.of(1960, 5, 1));
        assertThat(funmi.middleName()).isEqualTo("Adé");
        assertThat(funmi.lastName()).isEqualTo("Ògúnlèyé");
        assertThat(funmi.maidenName()).isEqualTo("Bánkọ́lé");
        assertThat(funmi.living()).isFalse();
        assertThat(back.links()).hasSize(4);
        assertThat(back.links()).filteredOn(l -> l.type() == ImportPlan.LinkType.SPOUSE_OF)
                .singleElement().extracting(ImportPlan.NewLink::startDate).isEqualTo(LocalDate.of(1985, 12, 26));
    }

    @Test
    void refusesHugeFiles() {
        StringBuilder sb = new StringBuilder("0 HEAD\n");
        for (int i = 0; i <= ImportPlan.MAX_PEOPLE; i++) sb.append("0 @I").append(i).append("@ INDI\n1 NAME A /B/\n");
        assertThatThrownBy(() -> ImportPlan.of(GedcomReader.read(sb.toString())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("5000");
    }

    @Test
    void exportsAdoptionAndDivorce() {
        UUID dad = UUID.randomUUID(), mum = UUID.randomUUID(), kid = UUID.randomUUID(),
                aunt = UUID.randomUUID(), uncle = UUID.randomUUID();
        List<GedcomWriter.Person> people = List.of(
                new GedcomWriter.Person(dad, "Pa", null, "A", null, null, Gender.MALE, null, null, true, null, null, null),
                new GedcomWriter.Person(mum, "Ma", null, "A", null, null, Gender.FEMALE, null, null, true, null, null, null),
                new GedcomWriter.Person(kid, "Kid", null, "A", null, null, Gender.FEMALE, null, null, true, null, null, null),
                new GedcomWriter.Person(aunt, "Aunt", null, "B", null, null, Gender.FEMALE, null, null, true, null, null, null),
                new GedcomWriter.Person(uncle, "Uncle", null, "B", null, null, Gender.MALE, null, null, true, null, null, null));
        List<GedcomWriter.Link> links = List.of(
                new GedcomWriter.Link(dad, mum, false, LocalDate.of(1990, 1, 1), null, true, LocalDate.of(1999, 5, 1)),
                new GedcomWriter.Link(uncle, aunt, false, null),
                new GedcomWriter.Link(dad, kid, true, null),
                new GedcomWriter.Link(mum, kid, true, null),
                new GedcomWriter.Link(aunt, kid, true, null, com.iran.kinship.ParentKind.ADOPTIVE, false, null),
                new GedcomWriter.Link(uncle, kid, true, null, com.iran.kinship.ParentKind.ADOPTIVE, false, null));

        String ged = GedcomWriter.write("Test", people, links, LocalDate.of(2026, 12, 16));
        assertThat(ged).contains("1 DIV\n2 DATE 1 MAY 1999");
        assertThat(ged).contains("2 PEDI adopted");
        assertThat(ged.split("1 FAMC", -1)).hasSize(3);   // the child belongs to two families
    }
}
