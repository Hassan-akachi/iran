package com.iran.gedcom;

import com.iran.person.Gender;

import java.time.LocalDate;
import java.util.*;

/**
 * Writes a family as GEDCOM 5.5.1 (UTF-8), which Ancestry, MyHeritage, FamilySearch, Gramps
 * and others can import.
 *
 * Ìran stores two edge types (PARENT_OF, SPOUSE_OF). GEDCOM groups people into FAM records
 * (a couple and their children), so the writer builds:
 *   - one FAM per married couple, with the children they have together
 *   - one FAM per other set of parents (a single parent, or parents who aren't married)
 *   - an adopted or fostered child is a child in both FAMs, with PEDI adopted/foster on the second
 *   - each of a man's marriages is its own FAM, so several wives export cleanly; DIV marks a divorce
 *
 * Privacy: phone, address, social links, photos and health records are never exported.
 */
public final class GedcomWriter {

    public record Person(UUID id, String firstName, String middleName, String lastName, String maidenName,
                         String preferredName, Gender gender, LocalDate birthDate, LocalDate deathDate,
                         boolean living, String placeOfBirth, String occupation, String biography) {}

    /**
     * @param kind     PARENT_OF only: BIRTH, ADOPTIVE or FOSTER (written as PEDI on the child's FAMC)
     * @param divorced SPOUSE_OF only: written as a DIV event on the couple's FAM
     */
    public record Link(UUID from, UUID to, boolean parentOf, LocalDate startDate,
                       com.iran.kinship.ParentKind kind, boolean divorced, LocalDate endDate) {

        public Link(UUID from, UUID to, boolean parentOf, LocalDate startDate) {
            this(from, to, parentOf, startDate, com.iran.kinship.ParentKind.BIRTH, false, null);
        }
    }

    private GedcomWriter() {}

    public static String write(String familyName, List<Person> people, List<Link> links, LocalDate today) {
        Map<UUID, String> xref = new LinkedHashMap<>();
        Map<UUID, Person> byId = new HashMap<>();
        for (Person p : people) {
            xref.put(p.id(), "@I" + (xref.size() + 1) + "@");
            byId.put(p.id(), p);
        }

        // Parents of each child BY KIND (an adopted child has a birth family and an adoptive one),
        // and every married couple.
        Map<UUID, Map<com.iran.kinship.ParentKind, Set<UUID>>> parentsOf = new HashMap<>();
        Map<Set<UUID>, LocalDate> couples = new LinkedHashMap<>();
        Map<Set<UUID>, Link> divorces = new HashMap<>();
        for (Link l : links) {
            if (!byId.containsKey(l.from()) || !byId.containsKey(l.to())) continue;
            if (l.parentOf()) {
                com.iran.kinship.ParentKind kind = l.kind() == null ? com.iran.kinship.ParentKind.BIRTH : l.kind();
                parentsOf.computeIfAbsent(l.to(), k -> new EnumMap<>(com.iran.kinship.ParentKind.class))
                        .computeIfAbsent(kind, k -> new HashSet<>()).add(l.from());
            } else {
                couples.putIfAbsent(Set.of(l.from(), l.to()), l.startDate());
                if (l.divorced()) divorces.put(Set.of(l.from(), l.to()), l);
            }
        }

        // FAM key = the set of parents. Couples first (so childless marriages still get a FAM).
        // A child's PEDI (pedigree) per FAM says birth, adopted or foster.
        Map<Set<UUID>, List<UUID>> fams = new LinkedHashMap<>();
        Map<UUID, Map<Set<UUID>, com.iran.kinship.ParentKind>> pedigree = new HashMap<>(); // child → FAM key → kind
        couples.keySet().forEach(c -> fams.put(c, new ArrayList<>()));
        for (Person p : people) { // in people order, so children come out oldest first when sorted by birth
            Map<com.iran.kinship.ParentKind, Set<UUID>> byKind = parentsOf.get(p.id());
            if (byKind == null) continue;
            byKind.forEach((kind, ps) -> {
                Set<UUID> key = Set.copyOf(ps);
                List<UUID> kids = fams.computeIfAbsent(key, k -> new ArrayList<>());
                if (!kids.contains(p.id())) kids.add(p.id());
                pedigree.computeIfAbsent(p.id(), k -> new HashMap<>()).put(key, kind);
            });
        }
        Map<Set<UUID>, String> famXref = new LinkedHashMap<>();
        fams.keySet().forEach(k -> famXref.put(k, "@F" + (famXref.size() + 1) + "@"));

        StringBuilder out = new StringBuilder();
        line(out, 0, "HEAD", null);
        line(out, 1, "SOUR", "IRAN");
        line(out, 2, "NAME", "Ìran");
        line(out, 1, "DATE", GedcomDate.format(today));
        line(out, 1, "GEDC", null);
        line(out, 2, "VERS", "5.5.1");
        line(out, 2, "FORM", "LINEAGE-LINKED");
        line(out, 1, "CHAR", "UTF-8");
        line(out, 1, "NOTE", "The " + familyName + " family tree, exported from Ìran.");

        for (Person p : people) {
            out.append("0 ").append(xref.get(p.id())).append(" INDI\n");
            String given = join(p.firstName(), p.middleName());
            String birthSurname = p.maidenName() != null ? p.maidenName() : p.lastName();
            line(out, 1, "NAME", (given == null ? "" : given) + " /" + (birthSurname == null ? "" : birthSurname) + "/");
            if (given != null) line(out, 2, "GIVN", given);
            if (birthSurname != null) line(out, 2, "SURN", birthSurname);
            if (p.preferredName() != null) line(out, 2, "NICK", p.preferredName());
            if (p.maidenName() != null && p.lastName() != null && !p.maidenName().equals(p.lastName())) {
                line(out, 1, "NAME", (given == null ? "" : given) + " /" + p.lastName() + "/");
                line(out, 2, "TYPE", "married");
            }
            line(out, 1, "SEX", switch (p.gender()) { case MALE -> "M"; case FEMALE -> "F"; default -> "U"; });
            if (p.birthDate() != null || p.placeOfBirth() != null) {
                line(out, 1, "BIRT", null);
                if (p.birthDate() != null) line(out, 2, "DATE", GedcomDate.format(p.birthDate()));
                if (p.placeOfBirth() != null) line(out, 2, "PLAC", p.placeOfBirth());
            }
            if (p.deathDate() != null) {
                line(out, 1, "DEAT", null);
                line(out, 2, "DATE", GedcomDate.format(p.deathDate()));
            } else if (!p.living()) {
                line(out, 1, "DEAT", "Y"); // known to have died, date unknown
            }
            if (p.occupation() != null) line(out, 1, "OCCU", p.occupation());
            if (p.biography() != null) note(out, p.biography());
            for (Map.Entry<Set<UUID>, String> f : famXref.entrySet()) {
                if (!fams.get(f.getKey()).contains(p.id())) continue;
                line(out, 1, "FAMC", f.getValue());
                com.iran.kinship.ParentKind kind = pedigree.getOrDefault(p.id(), Map.of()).get(f.getKey());
                if (kind == com.iran.kinship.ParentKind.ADOPTIVE) line(out, 2, "PEDI", "adopted");
                if (kind == com.iran.kinship.ParentKind.FOSTER) line(out, 2, "PEDI", "foster");
            }
            for (Map.Entry<Set<UUID>, String> f : famXref.entrySet()) {
                if (f.getKey().contains(p.id())) line(out, 1, "FAMS", f.getValue());
            }
        }

        for (Map.Entry<Set<UUID>, String> f : famXref.entrySet()) {
            out.append("0 ").append(f.getValue()).append(" FAM\n");
            List<UUID> parents = new ArrayList<>(f.getKey());
            // HUSB/WIFE by gender where we can; otherwise in a stable order.
            parents.sort(Comparator.comparing((UUID id) -> byId.get(id).gender() == Gender.FEMALE).thenComparing(UUID::toString));
            if (parents.size() == 2) {
                line(out, 1, "HUSB", xref.get(parents.get(0)));
                line(out, 1, "WIFE", xref.get(parents.get(1)));
            } else if (parents.size() == 1) {
                line(out, 1, byId.get(parents.get(0)).gender() == Gender.FEMALE ? "WIFE" : "HUSB", xref.get(parents.get(0)));
            }
            LocalDate married = couples.get(f.getKey());
            if (couples.containsKey(f.getKey())) {
                line(out, 1, "MARR", married == null ? "Y" : null);
                if (married != null) line(out, 2, "DATE", GedcomDate.format(married));
            }
            Link div = divorces.get(f.getKey());
            if (div != null) {
                line(out, 1, "DIV", div.endDate() == null ? "Y" : null);
                if (div.endDate() != null) line(out, 2, "DATE", GedcomDate.format(div.endDate()));
            }
            List<UUID> kids = new ArrayList<>(fams.get(f.getKey()));
            kids.sort(Comparator.comparing((UUID id) -> byId.get(id).birthDate(), Comparator.nullsLast(Comparator.naturalOrder())));
            for (UUID c : kids) line(out, 1, "CHIL", xref.get(c));
        }
        line(out, 0, "TRLR", null);
        return out.toString();
    }

    /** Multi-line text: first line on NOTE, the rest as CONT; long lines split with CONC. */
    private static void note(StringBuilder out, String text) {
        String[] paragraphs = text.split("\r\n|\r|\n", -1);
        for (int i = 0; i < paragraphs.length; i++) {
            String s = paragraphs[i];
            String tag = i == 0 ? "NOTE" : "CONT";
            int level = i == 0 ? 1 : 2;
            // GEDCOM lines should stay under 255 characters; split at 200 code points, never inside a pair.
            int cut = s.offsetByCodePoints(0, Math.min(200, s.codePointCount(0, s.length())));
            line(out, level, tag, s.substring(0, cut).isEmpty() ? null : s.substring(0, cut));
            while (cut < s.length()) {
                int next = s.offsetByCodePoints(cut, Math.min(200, s.codePointCount(cut, s.length())));
                line(out, 2, "CONC", s.substring(cut, next));
                cut = next;
            }
        }
    }

    private static void line(StringBuilder out, int level, String tag, String value) {
        out.append(level).append(' ').append(tag);
        if (value != null) out.append(' ').append(value.replace("\n", " ").replace("\r", " "));
        out.append('\n');
    }

    private static String join(String a, String b) {
        if (a == null) return b;
        return b == null ? a : a + " " + b;
    }
}
