package com.iran.media;

import com.iran.media.CloudinaryService.Variant;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

/**
 * Short-lived links to memory files: /api/v1/media/{mediaId}/{full|thumb}?e=<expiry>&s=<signature>.
 *
 * Why not a normal logged-in request? Images, video players and the PDF printer load a URL
 * themselves and can't add our "Authorization: Bearer" header. So the permission check happens
 * when the memory is read (only readers who may see it get a link), and the link carries an HMAC
 * of (media id, variant, expiry). Change any part and the signature no longer matches; wait past
 * the expiry and it stops working, so a forwarded link dies within about an hour.
 *
 * Expiry is rounded UP to the next 15 minutes: every feed load within those 15 minutes gets the
 * SAME link, so the phone's image cache still works. A link lives between [ttl] and ttl + 15 min.
 *
 * The key is derived from the JWT secret with its own label, like unsubscribe links, so one
 * leaked value can't forge the other. Pure apart from the clock, so it is unit tested.
 */
public final class MediaLinks {

    static final Duration BUCKET = Duration.ofMinutes(15);

    private final byte[] key;
    private final Duration ttl;
    private final Clock clock;

    public MediaLinks(String secret, Duration ttl, Clock clock) {
        this.key = hmac(secret.getBytes(StandardCharsets.UTF_8), "iran-media-links-v1");
        this.ttl = ttl;
        this.clock = clock;
    }

    /** The path (no host) and query for one file, valid from now for at least [ttl]. */
    public String path(UUID mediaId, Variant variant) {
        long bucket = BUCKET.toSeconds();
        long expires = ((clock.instant().plus(ttl).getEpochSecond() + bucket - 1) / bucket) * bucket;
        return "/api/v1/media/" + mediaId + "/" + name(variant) + "?e=" + expires + "&s=" + sign(mediaId, variant, expires);
    }

    /**
     * "https://iran-9y74.onrender.com" for the request being answered. Render ends HTTPS at its
     * proxy and tells us with X-Forwarded-Proto, so trust that header for the scheme only (it can
     * only change the answer the caller gets back). No request (a background job): "".
     */
    public static String baseUrl(jakarta.servlet.http.HttpServletRequest req) {
        if (req == null) return "";
        String proto = req.getHeader("X-Forwarded-Proto");
        if (proto != null) proto = proto.split(",")[0].trim().toLowerCase(Locale.ROOT);
        if (!"https".equals(proto) && !"http".equals(proto)) proto = req.getScheme();
        String host = req.getHeader("Host");
        if (host == null || !host.matches("[A-Za-z0-9.\\-]+(:\\d+)?")) {
            host = req.getLocalName() + ":" + req.getLocalPort();   // getServerName() would read Host again
        }
        return proto + "://" + host + req.getContextPath();
    }

    public enum Check { OK, BAD_SIGNATURE, EXPIRED }

    public Check check(UUID mediaId, Variant variant, long expires, String signature) {
        if (signature == null) return Check.BAD_SIGNATURE;
        boolean same = MessageDigest.isEqual(sign(mediaId, variant, expires).getBytes(StandardCharsets.US_ASCII),
                signature.getBytes(StandardCharsets.US_ASCII));
        if (!same) return Check.BAD_SIGNATURE;     // checked first: a forged link learns nothing about time
        return clock.instant().getEpochSecond() > expires ? Check.EXPIRED : Check.OK;
    }

    /** Seconds this link stays valid (for the Cache-Control header of the redirect). */
    public long secondsLeft(long expires) {
        return Math.max(0, expires - clock.instant().getEpochSecond());
    }

    /** The data saver's width: null, or 100..2000 rounded up to 100 (few sizes = fewer Cloudinary transformations). */
    public static Integer width(Integer w) {
        if (w == null || w <= 0) return null;
        return Math.min(2000, Math.max(100, ((w + 99) / 100) * 100));
    }

    public static String name(Variant v) {
        return v.name().toLowerCase(Locale.ROOT);
    }

    /** "full" / "thumb" → Variant, or null for anything else. */
    public static Variant variant(String s) {
        for (Variant v : Variant.values()) if (name(v).equals(s)) return v;
        return null;
    }

    String sign(UUID mediaId, Variant variant, long expires) {
        byte[] mac = hmac(key, mediaId + "|" + name(variant) + "|" + expires);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(mac).substring(0, 22); // 128 bits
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
