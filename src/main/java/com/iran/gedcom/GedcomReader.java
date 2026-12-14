package com.iran.gedcom;

import java.util.*;

/**
 * Reads GEDCOM 5.5 / 5.5.1 / 7.0 text, the standard export format of Ancestry, MyHeritage,
 * FamilySearch, Gramps and others. Each line is "LEVEL [@XREF@] TAG [VALUE]"; a line belongs to
 * the nearest line above it with a lower level.
 *
 * Only what Ìran stores is read; other tags are skipped. Lines that don't parse are skipped with a
 * warning instead of failing the whole file, because real-world exports are messy.
 */
public final class GedcomReader {

    private record Line(int level, String xref, String tag, String value, int number) {}

    private GedcomReader() {}

    public static GedcomFile read(String text) {
        List<String> warnings = new ArrayList<>();
        List<Line> lines = lines(text, warnings);
        List<GedcomFile.Indi> people = new ArrayList<>();
        List<GedcomFile.Fam> families = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {
            Line top = lines.get(i);
            if (top.level() != 0) continue;
            int end = i + 1;
            while (end < lines.size() && lines.get(end).level() > 0) end++;
            List<Line> body = lines.subList(i + 1, end);
            switch (top.tag()) {
                case "HEAD" -> checkCharset(body, warnings);
                case "INDI" -> people.add(indi(top.xref(), body));
                case "FAM" -> families.add(fam(top.xref(), body));
                default -> { /* SOUR, REPO, OBJE, NOTE, SUBM, TRLR: not used */ }
            }
            i = end - 1;
        }
        return new GedcomFile(people, families, warnings);
    }

    private static List<Line> lines(String text, List<String> warnings) {
        if (text.startsWith("﻿")) text = text.substring(1); // byte-order mark
        List<Line> out = new ArrayList<>();
        String[] raw = text.split("\r\n|\r|\n");
        for (int n = 0; n < raw.length; n++) {
            String s = raw[n].stripLeading(); // keep trailing spaces: CONC lines can end mid-sentence
            if (s.isEmpty()) continue;
            String[] p = s.split(" ", 3);
            try {
                int level = Integer.parseInt(p[0]);
                int k = 1;
                String xref = null;
                if (p.length > 1 && p[1].startsWith("@") && p[1].endsWith("@") && p[1].length() > 2) {
                    xref = p[1];
                    k = 2;
                    p = s.split(" ", 4); // re-split: LEVEL XREF TAG VALUE
                }
                if (p.length <= k) throw new IllegalArgumentException("no tag");
                String tag = p[k].toUpperCase(Locale.ROOT);
                String value = p.length > k + 1 ? p[k + 1] : null;
                out.add(new Line(level, xref, tag, value, n + 1));
            } catch (IllegalArgumentException e) {
                if (warnings.size() < 100) warnings.add("Line " + (n + 1) + " skipped: “" + abbreviate(s) + "”");
            }
        }
        return out;
    }

    private static void checkCharset(List<Line> head, List<String> warnings) {
        for (Line l : head) {
            if (l.tag().equals("CHAR") && l.value() != null && l.value().toUpperCase(Locale.ROOT).contains("ANSEL")) {
                warnings.add("This file uses the old ANSEL character set. Accented letters may look wrong; "
                        + "if they do, export again as UTF-8.");
            }
        }
    }

    private static GedcomFile.Indi indi(String xref, List<Line> body) {
        GedcomFile.Indi p = new GedcomFile.Indi();
        p.xref = xref;
        boolean sawName = false;
        for (int i = 0; i < body.size(); i++) {
            Line l = body.get(i);
            if (l.level() != 1) continue;
            List<Line> sub = children(body, i);
            switch (l.tag()) {
                case "NAME" -> {
                    if (sawName) {          // only the first NAME is the main one
                        if ("MARRIED".equalsIgnoreCase(value(sub, "TYPE"))) p.marriedSurname = surnameOf(l.value());
                        break;
                    }
                    sawName = true;
                    p.given = givenOf(l.value());
                    p.surname = surnameOf(l.value());
                    // GIVN / SURN override the slashes when present
                    if (value(sub, "GIVN") != null) p.given = value(sub, "GIVN");
                    if (value(sub, "SURN") != null) p.surname = value(sub, "SURN");
                    if (value(sub, "NICK") != null) p.nickname = value(sub, "NICK");
                    if (value(sub, "_MARNM") != null) p.marriedSurname = value(sub, "_MARNM");
                }
                case "SEX" -> p.sex = l.value() == null ? null : l.value().trim().toUpperCase(Locale.ROOT);
                case "BIRT" -> {
                    p.birthDate = value(sub, "DATE");
                    p.birthPlace = value(sub, "PLAC");
                }
                case "DEAT" -> {
                    p.died = true; // "1 DEAT Y" or a DEAT with no date still means they died
                    p.deathDate = value(sub, "DATE");
                    p.deathPlace = value(sub, "PLAC");
                }
                case "OCCU" -> p.occupation = l.value();
                case "NICK" -> p.nickname = l.value();
                case "_MARNM" -> p.marriedSurname = l.value();
                case "NOTE" -> {
                    // "1 NOTE @N1@" points to a shared note record; inline notes only.
                    if (l.value() != null && l.value().startsWith("@")) break;
                    String note = joined(l, sub);
                    p.note = p.note == null ? note : p.note + "\n\n" + note;
                }
                default -> { }
            }
        }
        return p;
    }

    private static GedcomFile.Fam fam(String xref, List<Line> body) {
        GedcomFile.Fam f = new GedcomFile.Fam();
        f.xref = xref;
        for (int i = 0; i < body.size(); i++) {
            Line l = body.get(i);
            if (l.level() != 1) continue;
            switch (l.tag()) {
                case "HUSB" -> f.husband = l.value();
                case "WIFE" -> f.wife = l.value();
                case "CHIL" -> { if (l.value() != null) f.children.add(l.value()); }
                case "MARR" -> f.marriageDate = value(children(body, i), "DATE");
                default -> { }
            }
        }
        return f;
    }

    /** The lines nested under body[i]. */
    private static List<Line> children(List<Line> body, int i) {
        int level = body.get(i).level();
        int end = i + 1;
        while (end < body.size() && body.get(end).level() > level) end++;
        return body.subList(i + 1, end);
    }

    /** Value of the first direct child with this tag. */
    private static String value(List<Line> sub, String tag) {
        if (sub.isEmpty()) return null;
        int level = sub.get(0).level();
        for (Line l : sub) {
            if (l.level() == level && l.tag().equals(tag) && l.value() != null && !l.value().isBlank()) {
                return l.value().trim();
            }
        }
        return null;
    }

    /** NOTE text with its CONT (new line) and CONC (same line) continuations. */
    private static String joined(Line first, List<Line> sub) {
        StringBuilder sb = new StringBuilder(first.value() == null ? "" : first.value());
        for (Line l : sub) {
            if (l.level() != first.level() + 1) continue;
            if (l.tag().equals("CONT")) sb.append('\n').append(l.value() == null ? "" : l.value());
            else if (l.tag().equals("CONC")) sb.append(l.value() == null ? "" : l.value());
        }
        return sb.toString().strip();
    }

    /** "Adewale Olu /Ogunleye/" → "Adewale Olu". */
    static String givenOf(String name) {
        if (name == null) return null;
        int slash = name.indexOf('/');
        String given = (slash < 0 ? name : name.substring(0, slash) + name.substring(name.lastIndexOf('/') + 1)).trim();
        return given.isEmpty() ? null : given.replaceAll("\\s+", " ");
    }

    /** "Adewale Olu /Ogunleye/" → "Ogunleye". */
    static String surnameOf(String name) {
        if (name == null) return null;
        int a = name.indexOf('/'), b = name.lastIndexOf('/');
        if (a < 0 || b <= a) return null;
        String s = name.substring(a + 1, b).trim();
        return s.isEmpty() ? null : s;
    }

    private static String abbreviate(String s) {
        return s.length() > 60 ? s.substring(0, 57) + "…" : s;
    }
}
