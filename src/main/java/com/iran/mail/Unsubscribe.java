package com.iran.mail;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.UUID;

/**
 * Signed unsubscribe links: /email/unsubscribe?u=<user>&k=<digest|reminders>&s=<signature>.
 * The link works without logging in (one tap from the email), and the HMAC stops anyone from
 * unsubscribing other people by changing the user id. Pure, so it is unit tested.
 */
public final class Unsubscribe {

    public enum Kind { DIGEST, REMINDERS }

    private final byte[] key;

    /** The key is derived from the JWT secret with a label, so one leaked value can't forge the other. */
    public Unsubscribe(String secret) {
        this.key = hmac(secret.getBytes(StandardCharsets.UTF_8), "iran-unsubscribe-v1");
    }

    public String sign(UUID user, Kind kind) {
        byte[] mac = hmac(key, user + "|" + kind.name());
        return Base64.getUrlEncoder().withoutPadding().encodeToString(mac).substring(0, 22); // 128 bits
    }

    public boolean verify(UUID user, Kind kind, String signature) {
        if (signature == null) return false;
        return MessageDigest.isEqual(sign(user, kind).getBytes(StandardCharsets.US_ASCII),
                signature.getBytes(StandardCharsets.US_ASCII));
    }

    public String url(String publicUrl, UUID user, Kind kind) {
        return publicUrl.replaceAll("/+$", "") + "/email/unsubscribe?u=" + user + "&k=" + kind.name().toLowerCase()
                + "&s=" + sign(user, kind);
    }

    private static byte[] hmac(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
