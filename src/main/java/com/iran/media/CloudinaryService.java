package com.iran.media;

import com.iran.common.DomainRuleException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Direct-to-storage uploads:
 *
 *   app ──(1) "may I upload?"──────────▶ our API  (checks role, signs)
 *   app ◀─(2) signature, folder, time── our API
 *   app ──(3) file + signature─────────▶ Cloudinary  (the file never passes through our server)
 *   app ──(4) create memory with publicId▶ our API  (checks publicId is in this family's folder)
 *
 * Why: our free server has 512 MB of RAM and 0.1 CPU; streaming videos through it would be
 * slow and could crash it. This is the same pattern as S3 "pre-signed URLs".
 */
@Service
public class CloudinaryService {

    private final CloudinaryProperties props;

    public CloudinaryService(CloudinaryProperties props) {
        this.props = props;
    }

    /** type = "authenticated" for protected memory files (the app must send it too), null for public ones. */
    public record UploadSignature(String uploadUrl, String cloudName, String apiKey,
                                  long timestamp, String folder, String signature, String type) {}

    /** Cloudinary delivery types. */
    public static final String PUBLIC = "upload";
    public static final String PROTECTED = "authenticated";

    /** Which picture of a memory file a link opens. */
    public enum Variant { FULL, THUMB }

    public boolean enabled() {
        return props.enabled();
    }

    /** Each family gets its own folder, so one family can't attach another family's files. */
    public String folderFor(UUID familyId) {
        return "iran/" + familyId;
    }

    public boolean belongsToFamily(String publicId, UUID familyId) {
        return publicId != null && publicId.startsWith(folderFor(familyId) + "/") && !publicId.contains("..");
    }

    /**
     * Valid for about an hour (Cloudinary rejects older timestamps).
     * protect = true for memory files: "type=authenticated" is part of what is signed, so the app
     * can't drop it and quietly upload a public file instead.
     */
    public UploadSignature signUpload(UUID familyId, boolean protect) {
        requireEnabled();
        long timestamp = Instant.now().getEpochSecond();
        String folder = folderFor(familyId);
        Map<String, String> params = new java.util.HashMap<>(Map.of("folder", folder, "timestamp", String.valueOf(timestamp)));
        if (protect) params.put("type", PROTECTED);
        String signature = CloudinarySigner.sign(params, props.apiSecret());
        return new UploadSignature(
                "https://api.cloudinary.com/v1_1/" + props.cloudName() + "/auto/upload",
                props.cloudName(), props.apiKey(), timestamp, folder, signature, protect ? PROTECTED : null);
    }

    /**
     * Where a memory file really is, for our /api/v1/media redirect. For an authenticated file the
     * address carries a signature only our API secret can make: "s--" + first 8 characters of
     * base64url(SHA-1(transformation/publicId + secret)) + "--". It doesn't expire by itself; our
     * own link in front of it does, and the app never stores this address.
     *
     * width (optional, 100..2000) and eco come from the app's data saver.
     */
    public String deliveryUrl(MediaKind kind, String publicId, String delivery, Variant variant, Integer width, boolean eco) {
        requireEnabled();
        String q = eco ? "q_auto:eco" : "q_auto";
        String resource = kind == MediaKind.PHOTO ? "image" : "video";
        String transformation;
        String file = publicId;
        switch (kind) {
            case PHOTO -> transformation = variant == Variant.THUMB
                    ? "c_fill,g_auto,w_" + (width == null ? 400 : width) + ",h_" + (width == null ? 400 : width) + ",f_auto," + q
                    : (width == null ? "" : "c_limit,w_" + width + ",") + "f_auto," + q;
            case VIDEO -> {
                if (variant == Variant.THUMB) {
                    int px = width == null ? 400 : width;
                    transformation = "so_0,c_fill,w_" + px + ",h_" + px;
                    file = publicId + ".jpg";
                } else {
                    transformation = "f_auto," + q;
                }
            }
            case AUDIO -> {
                transformation = "";
                file = publicId + ".mp3";
            }
            default -> throw new IllegalArgumentException("Unknown media kind " + kind);
        }
        String path = transformation.isEmpty() ? file : transformation + "/" + file;
        String base = "https://res.cloudinary.com/" + props.cloudName() + "/" + resource + "/";
        if (!PROTECTED.equals(delivery)) return base + "upload/" + path;
        return base + "authenticated/s--" + urlSignature(path, props.apiSecret()) + "--/" + path;
    }

    /** Cloudinary's delivery-URL signature. Pure; checked against Cloudinary's own SDK examples. */
    static String urlSignature(String toSign, String apiSecret) {
        try {
            byte[] sha1 = java.security.MessageDigest.getInstance("SHA-1")
                    .digest((toSign + apiSecret).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.Base64.getUrlEncoder().encodeToString(sha1).substring(0, 8);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Delivery URL. f_auto,q_auto lets Cloudinary pick a small format (WebP, AVIF...) per device. */
    public String url(MediaKind kind, String publicId) {
        requireEnabled();
        String base = "https://res.cloudinary.com/" + props.cloudName();
        return switch (kind) {
            case PHOTO -> base + "/image/upload/f_auto,q_auto/" + publicId;
            case VIDEO -> base + "/video/upload/f_auto,q_auto/" + publicId;
            case AUDIO -> base + "/video/upload/" + publicId + ".mp3";
        };
    }

    /** Square 400 px preview for grids; for videos, the first frame. Voice notes have none. */
    public String thumbnailUrl(MediaKind kind, String publicId) {
        requireEnabled();
        String base = "https://res.cloudinary.com/" + props.cloudName();
        return switch (kind) {
            case PHOTO -> base + "/image/upload/c_fill,g_auto,w_400,h_400,f_auto,q_auto/" + publicId;
            case VIDEO -> base + "/video/upload/so_0,c_fill,w_400,h_400/" + publicId + ".jpg";
            case AUDIO -> null;
        };
    }

    /** Square 400 px crop centred on the face, for profile photos. */
    public String avatarUrl(String publicId) {
        requireEnabled();
        return "https://res.cloudinary.com/" + props.cloudName() + "/image/upload/c_fill,g_face,w_400,h_400,f_auto,q_auto/" + publicId;
    }

    /** Fits inside 400×400 without cropping, for family logos. */
    public String logoUrl(String publicId) {
        requireEnabled();
        return "https://res.cloudinary.com/" + props.cloudName() + "/image/upload/c_fit,w_400,h_400,f_auto,q_auto/" + publicId;
    }

    private void requireEnabled() {
        if (!props.enabled()) {
            throw new DomainRuleException("Media uploads are not configured on this server (set CLOUDINARY_* variables)");
        }
    }

    /**
     * A file: its public_id, Cloudinary resource type ("image" or "video"; audio is "video") and
     * delivery type ("upload" or "authenticated").
     */
    public record MediaRef(String publicId, String resourceType, String type) {
        /** Profile photos and logos are public uploads. */
        public MediaRef(String publicId, String resourceType) {
            this(publicId, resourceType, PUBLIC);
        }
    }

    private final java.net.http.HttpClient http = java.net.http.HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(10)).build();

    /**
     * Deletes one file with a signed Admin API call. Throws on failure so the background job
     * that called it is retried. "not found" counts as done: deleting twice is harmless
     * (the job is idempotent), which matters because a job can run more than once.
     */
    public void destroy(MediaRef f) throws java.io.IOException, InterruptedException {
        if (!props.enabled()) return;
        String type = f.type() == null ? PUBLIC : f.type();
        var res = signedPost(f.resourceType() + "/destroy",
                Map.of("public_id", f.publicId(), "type", type, "invalidate", "true"));
        if (res.statusCode() == 200 && res.body().contains("not found") && PUBLIC.equals(type)) {
            // Queued before the file was moved to "authenticated" by MediaProtectJob: try there.
            res = signedPost(f.resourceType() + "/destroy",
                    Map.of("public_id", f.publicId(), "type", PROTECTED, "invalidate", "true"));
        }
        if (res.statusCode() != 200 || !(res.body().contains("\"ok\"") || res.body().contains("not found"))) {
            throw new java.io.IOException("Cloudinary destroy " + res.statusCode() + ": " + res.body());
        }
    }

    /**
     * Turns an old public file into an authenticated one ("rename" to the same public_id with
     * to_type). invalidate=true asks the CDN to forget the public copy. Throws on failure so
     * the job tries again later; "not found" means it was already moved, which counts as done.
     */
    public void protect(MediaRef f) throws java.io.IOException, InterruptedException {
        if (!props.enabled()) return;
        var res = signedPost(f.resourceType() + "/rename", Map.of(
                "from_public_id", f.publicId(), "to_public_id", f.publicId(),
                "type", PUBLIC, "to_type", PROTECTED, "invalidate", "true"));
        boolean done = res.statusCode() == 200 || (res.statusCode() == 404 && res.body().contains("not found"));
        if (!done) throw new java.io.IOException("Cloudinary rename " + res.statusCode() + ": " + res.body());
    }

    /** A signed Upload API call (form-encoded, SHA-1 signature as for uploads). */
    private java.net.http.HttpResponse<String> signedPost(String path, Map<String, String> values)
            throws java.io.IOException, InterruptedException {
        var signed = new java.util.TreeMap<String, String>(values);
        signed.put("timestamp", String.valueOf(Instant.now().getEpochSecond()));
        var params = new java.util.TreeMap<String, String>(signed);
        params.put("signature", CloudinarySigner.sign(signed, props.apiSecret()));
        params.put("api_key", props.apiKey());
        String body = params.entrySet().stream()
                .map(e -> e.getKey() + "=" + java.net.URLEncoder.encode(e.getValue(), java.nio.charset.StandardCharsets.UTF_8))
                .collect(java.util.stream.Collectors.joining("&"));
        var req = java.net.http.HttpRequest.newBuilder(java.net.URI.create(
                        "https://api.cloudinary.com/v1_1/" + props.cloudName() + "/" + path))
                .timeout(java.time.Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(body)).build();
        return http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
    }
}
