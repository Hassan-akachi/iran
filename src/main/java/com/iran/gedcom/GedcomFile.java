package com.iran.gedcom;

import java.util.ArrayList;
import java.util.List;

/** What the reader understood from a .ged file: people (INDI) and families (FAM). */
public record GedcomFile(List<Indi> people, List<Fam> families, List<String> warnings) {

    public static final class Indi {
        public String xref;            // "@I1@"
        public String given;           // "Adewale Olu"
        public String surname;         // birth surname
        public String marriedSurname;  // _MARNM, if the file has it
        public String nickname;        // NICK
        public String sex;             // "M", "F", "U"
        public String birthDate;
        public String birthPlace;
        public boolean died;           // DEAT present, even without a date
        public String deathDate;
        public String deathPlace;
        public String occupation;
        public String note;
    }

    public static final class Fam {
        public String xref;
        public String husband;
        public String wife;
        public final List<String> children = new ArrayList<>();
        public String marriageDate;
    }
}
