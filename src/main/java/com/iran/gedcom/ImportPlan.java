package com.iran.gedcom;

import com.iran.kinship.FamilyGraph;
import com.iran.person.Gender;

import java.time.LocalDate;
import java.util.*;

/**
 * Turns a parsed GEDCOM file into the people and links Ìran will create, checking every link
 * against the same family rules the app enforces (two parents at most, nobody their own
 * ancestor, no self-links). A link that breaks a rule is skipped with a warning; the rest of the
 * file still imports. Pure Java: nothing is saved here, so the same plan powers the preview.
 */
public final class ImportPlan {

    public static final int MAX_PEOPLE = 5000;

    public record NewPerson(String key, String firstName, String middleName, String lastName, String maidenName,
                            String preferredName, Gender gender, LocalDate birthDate, LocalDate deathDate,
                            boolean living, String placeOfBirth, String occupation, String biography) {
        public String displayName() {
            return (preferredName != null ? preferredName : firstName) + (lastName != null ? " " + lastName : "");
        }
    }

    public enum LinkType { PARENT_OF, SPOUSE_OF }

    /** from/to are NewPerson keys (the GEDCOM xrefs). */
    public record NewLink(String from, String to, LinkType type, LocalDate startDate) {}

    private final List<NewPerson> people = new ArrayList<>();
    private final List<NewLink> links = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();
    private int skippedWarnings;

    public List<NewPerson> people() { return people; }
    public List<NewLink> links() { return links; }
    public List<String> warnings() { return warnings; }
    /** Warnings beyond the first 50 are only counted. */
    public int moreWarnings() { return skippedWarnings; }

    public static ImportPlan of(GedcomFile file) {
        ImportPlan plan = new ImportPlan();
        file.warnings().forEach(plan::warn);
        if (file.people().size() > MAX_PEOPLE) {
            throw new IllegalArgumentException("This file has " + file.people().size()
                    + " people; Ìran imports up to " + MAX_PEOPLE + " at a time");
        }

        // Temporary ids so the real graph rules can run before anything is saved.
        FamilyGraph graph = new FamilyGraph();
        Map<String, UUID> temp = new HashMap<>();
        Map<String, NewPerson> byKey = new HashMap<>();
        for (GedcomFile.Indi indi : file.people()) {
            if (indi.xref == null || byKey.containsKey(indi.xref)) {
                plan.warn("A person without a unique id (" + indi.xref + ") was skipped");
                continue;
            }
            NewPerson p = plan.person(indi);
            plan.people.add(p);
            byKey.put(p.key(), p);
            UUID id = UUID.randomUUID();
            temp.put(p.key(), id);
            graph.addPerson(id, p.displayName(), p.gender());
        }

        for (GedcomFile.Fam fam : file.families()) {
            String a = fam.husband, b = fam.wife;
            if (a != null && !temp.containsKey(a)) { plan.warn("Family " + fam.xref + " points to a missing person " + a); a = null; }
            if (b != null && !temp.containsKey(b)) { plan.warn("Family " + fam.xref + " points to a missing person " + b); b = null; }

            if (a != null && b != null && !a.equals(b) && !graph.spousesOf(temp.get(a)).contains(temp.get(b))) {
                graph.addSpouses(temp.get(a), temp.get(b));
                plan.links.add(new NewLink(a, b, LinkType.SPOUSE_OF, GedcomDate.exact(fam.marriageDate)));
            }
            for (String child : fam.children) {
                if (!temp.containsKey(child)) { plan.warn("Family " + fam.xref + " lists a missing child " + child); continue; }
                for (String parent : new String[] {a, b}) {
                    if (parent == null || graph.parentsOf(temp.get(child)).contains(temp.get(parent))) continue;
                    String problem = plan.parentProblem(graph, temp.get(parent), temp.get(child));
                    if (problem != null) {
                        plan.warn("Skipped “" + byKey.get(parent).displayName() + " is a parent of "
                                + byKey.get(child).displayName() + "”: " + problem);
                        continue;
                    }
                    graph.addParentOf(temp.get(parent), temp.get(child));
                    plan.links.add(new NewLink(parent, child, LinkType.PARENT_OF, null));
                }
            }
        }
        return plan;
    }

    private String parentProblem(FamilyGraph g, UUID parent, UUID child) {
        if (parent.equals(child)) return "someone can't be their own parent";
        if (g.parentsOf(child).size() >= 2) return "they already have two parents";
        if (g.wouldCreateCycle(parent, child)) return "that would make someone their own ancestor";
        return null;
    }

    private NewPerson person(GedcomFile.Indi i) {
        List<String> givenParts = i.given == null ? List.of() : List.of(i.given.split(" "));
        String first = givenParts.isEmpty() ? null : givenParts.get(0);
        String middle = givenParts.size() > 1 ? String.join(" ", givenParts.subList(1, givenParts.size())) : null;
        String last = i.marriedSurname != null ? i.marriedSurname : i.surname;
        String maiden = i.marriedSurname != null && i.surname != null && !i.surname.equalsIgnoreCase(i.marriedSurname)
                ? i.surname : null;
        if (first == null) {
            first = "Unknown";
            warn(i.xref + " has no first name; imported as “Unknown”");
        }

        LocalDate birth = GedcomDate.exact(i.birthDate);
        LocalDate death = GedcomDate.exact(i.deathDate);
        if (birth != null && death != null && death.isBefore(birth)) {
            warn(first + " " + Objects.toString(last, "") + ": death date is before birth date; death date left out");
            death = null;
        }

        // Vague dates and death place go into the life story so nothing is lost.
        List<String> story = new ArrayList<>();
        if (birth == null && i.birthDate != null) story.add("Born " + GedcomDate.describe(i.birthDate) + ".");
        if (death == null && i.deathDate != null) story.add("Died " + GedcomDate.describe(i.deathDate) + ".");
        if (i.deathPlace != null) story.add("Died in " + i.deathPlace + ".");
        if (i.note != null) story.add(i.note);
        String biography = story.isEmpty() ? null : String.join("\n\n", story);

        Gender gender = switch (i.sex == null ? "" : i.sex) {
            case "M" -> Gender.MALE;
            case "F" -> Gender.FEMALE;
            default -> Gender.UNKNOWN;
        };
        return new NewPerson(i.xref, cut(first, 80), cut(middle, 80), cut(last, 80), cut(maiden, 80),
                cut(i.nickname, 80), gender, birth, death, !i.died && death == null,
                cut(i.birthPlace, 120), cut(i.occupation, 120), cut(biography, 5000));
    }

    private void warn(String w) {
        if (warnings.size() < 50) warnings.add(w);
        else skippedWarnings++;
    }

    private static String cut(String s, int max) {
        if (s == null || s.isBlank()) return null;
        s = s.strip();
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
