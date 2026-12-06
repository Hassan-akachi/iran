package com.iran.invite;

import java.security.SecureRandom;
import java.util.Locale;

/**
 * Invite codes like "K7MQ-4XPA": easy to read out on a phone call or type from WhatsApp.
 * No 0/O or 1/I/L, so nobody mixes them up. 31 characters ^ 8 ≈ 850 billion possible codes.
 */
public final class InviteCodes {

    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private InviteCodes() {}

    public static String generate() {
        StringBuilder sb = new StringBuilder(9);
        for (int i = 0; i < 8; i++) {
            if (i == 4) sb.append('-');
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    /** Accept "k7mq4xpa", " K7MQ-4XPA " etc. */
    public static String normalize(String input) {
        String s = input.trim().toUpperCase(Locale.ROOT).replace("-", "").replace(" ", "");
        return s.length() == 8 ? s.substring(0, 4) + "-" + s.substring(4) : s;
    }
}
