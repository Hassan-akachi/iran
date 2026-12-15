package com.iran.legal;

import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * The Privacy Policy and Terms of Use: one copy (Markdown in src/main/resources/legal/), served
 * to the app as Markdown and to browsers / app stores as HTML at /legal/privacy and /legal/terms.
 *
 * Change VERSION whenever either document changes in a way users must agree to again: every
 * user whose accepted version differs is asked to accept before using the app.
 */
public final class LegalDocs {

    /** Bump on any material change to either document (date of the change). */
    public static final String VERSION = "2026-12-15";

    private LegalDocs() {}

    public static String privacyMarkdown() { return load("legal/privacy-policy.md"); }

    public static String termsMarkdown() { return load("legal/terms-of-use.md"); }

    private static String load(String path) {
        try (var in = new ClassPathResource(path).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Just enough Markdown → HTML for these two documents: #/##/### headings, paragraphs,
     * "- " bullets, **bold** and [links](url). Text is HTML-escaped first; only http(s) and
     * mailto links become anchors.
     */
    public static String toHtml(String title, String md) {
        StringBuilder body = new StringBuilder();
        boolean inList = false;
        StringBuilder para = new StringBuilder();
        for (String raw : md.split("\\R")) {
            String line = raw.strip();
            boolean bullet = line.startsWith("- ");
            if (line.isEmpty() || line.startsWith("#") || bullet) {
                if (!para.isEmpty()) {
                    body.append("<p>").append(inline(para.toString().strip())).append("</p>\n");
                    para.setLength(0);
                }
            }
            if (!bullet && inList && !line.isEmpty()) {
                body.append("</ul>\n");
                inList = false;
            }
            if (line.isEmpty()) continue;
            if (line.startsWith("### ")) body.append("<h3>").append(inline(line.substring(4))).append("</h3>\n");
            else if (line.startsWith("## ")) body.append("<h2>").append(inline(line.substring(3))).append("</h2>\n");
            else if (line.startsWith("# ")) body.append("<h1>").append(inline(line.substring(2))).append("</h1>\n");
            else if (bullet) {
                if (!inList) {
                    body.append("<ul>\n");
                    inList = true;
                }
                body.append("<li>").append(inline(line.substring(2))).append("</li>\n");
            } else para.append(line).append(' ');
        }
        if (!para.isEmpty()) body.append("<p>").append(inline(para.toString().strip())).append("</p>\n");
        if (inList) body.append("</ul>\n");
        return """
                <!DOCTYPE html><html lang="en"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>%s · Ìran</title>
                <style>body{font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;max-width:760px;margin:40px auto;padding:0 20px;line-height:1.6;color:#1b1d23}
                h1{color:#1E2A5A}h2{margin-top:2em;color:#1E2A5A}a{color:#1E2A5A}li{margin:.3em 0}</style></head>
                <body>%s</body></html>""".formatted(escape(title), body);
    }

    static String inline(String s) {
        String out = escape(s);
        out = out.replaceAll("\\*\\*(.+?)\\*\\*", "<strong>$1</strong>");
        out = out.replaceAll("\\[([^\\]]+)\\]\\(((?:https?://|mailto:|/)[^)\\s]+)\\)", "<a href=\"$2\">$1</a>");
        return out;
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
