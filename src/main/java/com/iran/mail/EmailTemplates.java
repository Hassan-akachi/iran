package com.iran.mail;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Builds the emails (HTML plus a plain-text part, which spam filters and some readers want).
 * Pure functions, unit tested. Every value from users is HTML-escaped: a family named
 * "<script>" must arrive as text.
 *
 * Email HTML is old-fashioned on purpose: tables and inline styles, because Gmail and Outlook
 * strip <style> blocks and modern layout.
 */
public final class EmailTemplates {

    private EmailTemplates() {}

    public record DigestItem(LocalDate date, String title, String subtitle) {}

    public record FamilyDigest(String familyName, List<DigestItem> comingUp, int newMemories,
                               List<String> memoryTitles, int newPeople) {
        public boolean isEmpty() {
            return comingUp.isEmpty() && newMemories == 0 && newPeople == 0;
        }
    }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    public static EmailMessage digest(String to, String name, List<FamilyDigest> families, String appUrl, String unsubscribeUrl) {
        List<FamilyDigest> withNews = families.stream().filter(f -> !f.isEmpty()).toList();
        String subject = withNews.size() == 1
                ? "This week in the " + withNews.get(0).familyName() + " family"
                : "This week in your families";

        StringBuilder html = new StringBuilder();
        StringBuilder text = new StringBuilder();
        html.append(p("Ẹ n lẹ, " + esc(firstName(name)) + ". Here's your family week."));
        text.append("Ẹ n lẹ, ").append(firstName(name)).append(". Here's your family week.\n\n");

        for (FamilyDigest f : withNews) {
            html.append("<h2 style=\"font-size:18px;color:#1E2A5A;margin:24px 0 8px\">")
                    .append(esc(f.familyName())).append(" family</h2>");
            text.append("== ").append(f.familyName()).append(" family ==\n");
            if (!f.comingUp().isEmpty()) {
                html.append(p("<b>Coming up</b>")).append("<table cellpadding=\"4\" style=\"border-collapse:collapse\">");
                text.append("Coming up:\n");
                for (DigestItem i : f.comingUp()) {
                    html.append("<tr><td style=\"color:#A8741A;white-space:nowrap;vertical-align:top\">")
                            .append(DAY.format(i.date())).append("</td><td>").append(esc(i.title()));
                    if (i.subtitle() != null) html.append(" <span style=\"color:#737A88\">· ").append(esc(i.subtitle())).append("</span>");
                    html.append("</td></tr>");
                    text.append("  ").append(DAY.format(i.date())).append("  ").append(i.title())
                            .append(i.subtitle() == null ? "" : " · " + i.subtitle()).append('\n');
                }
                html.append("</table>");
            }
            if (f.newMemories() > 0) {
                String line = f.newMemories() + (f.newMemories() == 1 ? " new memory" : " new memories");
                html.append(p("<b>" + line + "</b>" + (f.memoryTitles().isEmpty() ? ""
                        : ": " + String.join(", ", f.memoryTitles().stream().map(t -> "“" + esc(t) + "”").toList()))));
                text.append(line).append(f.memoryTitles().isEmpty() ? "" : ": " + String.join(", ", f.memoryTitles())).append('\n');
            }
            if (f.newPeople() > 0) {
                String line = f.newPeople() + (f.newPeople() == 1 ? " person" : " people") + " added to the tree";
                html.append(p(line));
                text.append(line).append('\n');
            }
            text.append('\n');
        }
        return new EmailMessage(to, subject, layout(html.toString(), appUrl, unsubscribeUrl, "the weekly digest"),
                text + "Open Ìran: " + appUrl + "\n\nStop the weekly digest: " + unsubscribeUrl + "\n", unsubscribeUrl);
    }

    public static EmailMessage reminder(String to, String title, String body, String appUrl, String unsubscribeUrl) {
        String html = "<h2 style=\"font-size:20px;color:#1E2A5A;margin:0 0 8px\">" + esc(title) + "</h2>"
                + (body == null ? "" : p(esc(body)));
        return new EmailMessage(to, title, layout(html, appUrl, unsubscribeUrl, "email reminders"),
                title + "\n" + (body == null ? "" : body + "\n") + "\nOpen Ìran: " + appUrl
                        + "\n\nStop email reminders: " + unsubscribeUrl + "\n", unsubscribeUrl);
    }

    static String layout(String content, String appUrl, String unsubscribeUrl, String what) {
        return "<!doctype html><html><body style=\"margin:0;background:#FBF8F2\">"
                + "<table width=\"100%\" cellpadding=\"0\" cellspacing=\"0\"><tr><td align=\"center\" style=\"padding:24px 12px\">"
                + "<table width=\"560\" cellpadding=\"0\" cellspacing=\"0\" style=\"max-width:560px;background:#ffffff;border-radius:12px;"
                + "font-family:Georgia,'Times New Roman',serif;color:#2A2D35;font-size:15px;line-height:1.5\">"
                + "<tr><td style=\"background:#1E2A5A;border-radius:12px 12px 0 0;padding:16px 24px;color:#E0A63A;"
                + "font-family:Arial,sans-serif;font-size:12px;letter-spacing:2px\">ÌRAN</td></tr>"
                + "<tr><td style=\"padding:24px\">" + content
                + "<p style=\"margin:24px 0 0\"><a href=\"" + esc(appUrl) + "\" style=\"background:#1E2A5A;color:#ffffff;"
                + "padding:10px 18px;border-radius:8px;text-decoration:none;font-family:Arial,sans-serif\">Open Ìran</a></p>"
                + "</td></tr></table>"
                + "<p style=\"font-family:Arial,sans-serif;font-size:12px;color:#737A88\">You get this because "
                + esc(what) + " is on in your Ìran settings. <a href=\"" + esc(unsubscribeUrl)
                + "\" style=\"color:#737A88\">Unsubscribe</a></p>"
                + "</td></tr></table></body></html>";
    }

    private static String p(String inner) {
        return "<p style=\"margin:0 0 12px\">" + inner + "</p>";
    }

    static String firstName(String name) {
        if (name == null || name.isBlank()) return "there";
        return name.trim().split("\\s+")[0];
    }

    public static String esc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            switch (c) {
                case '<' -> b.append("&lt;");
                case '>' -> b.append("&gt;");
                case '&' -> b.append("&amp;");
                case '"' -> b.append("&quot;");
                case '\'' -> b.append("&#39;");
                default -> b.append(c);
            }
        }
        return b.toString();
    }
}
