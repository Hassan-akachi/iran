package com.iran.person;

import java.net.URI;
import java.util.Locale;

/**
 * Turns what a relative types ("@tolu.dev", "tolu", "+234 800 000 0008" or a full link)
 * into a safe, clickable https URL for each platform.
 *
 * Security: only http(s) links are ever stored. A link like "javascript:alert(1)" would run
 * code when tapped in a browser, so anything that isn't http(s) is rejected (stored XSS).
 */
public final class SocialLinks {

    private SocialLinks() {}

    public static String normalize(SocialPlatform platform, String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Social link is empty");
        String v = value.trim();

        if (v.contains("://")) return requireHttpUrl(v);

        if (platform == SocialPlatform.WEBSITE) return requireHttpUrl("https://" + v);

        if (platform == SocialPlatform.WHATSAPP) {
            String digits = v.replaceAll("[^0-9]", "");
            if (digits.length() < 7 || digits.length() > 15) {
                throw new IllegalArgumentException("WhatsApp needs a phone number with country code");
            }
            return "https://wa.me/" + digits;
        }

        String handle = v.startsWith("@") ? v.substring(1) : v;
        if (!handle.matches("[A-Za-z0-9._-]{1,100}")) {
            throw new IllegalArgumentException("That doesn't look like a valid " + label(platform) + " username");
        }
        return switch (platform) {
            case FACEBOOK -> "https://www.facebook.com/" + handle;
            case INSTAGRAM -> "https://www.instagram.com/" + handle;
            case X -> "https://x.com/" + handle;
            case LINKEDIN -> "https://www.linkedin.com/in/" + handle;
            case TIKTOK -> "https://www.tiktok.com/@" + handle;
            case YOUTUBE -> "https://www.youtube.com/@" + handle;
            case WHATSAPP, WEBSITE -> throw new IllegalStateException("handled above");
        };
    }

    private static String requireHttpUrl(String raw) {
        URI uri;
        try {
            uri = URI.create(raw);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("That link isn't a valid web address");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!(scheme.equals("https") || scheme.equals("http")) || uri.getHost() == null || raw.length() > 500) {
            throw new IllegalArgumentException("Links must start with https:// and include a site name");
        }
        return uri.toString();
    }

    private static String label(SocialPlatform p) {
        return p.name().charAt(0) + p.name().substring(1).toLowerCase(Locale.ROOT);
    }
}
