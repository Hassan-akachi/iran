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

    public record UploadSignature(String uploadUrl, String cloudName, String apiKey,
                                  long timestamp, String folder, String signature) {}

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

    /** Valid for about an hour (Cloudinary rejects older timestamps). */
    public UploadSignature signUpload(UUID familyId) {
        requireEnabled();
        long timestamp = Instant.now().getEpochSecond();
        String folder = folderFor(familyId);
        String signature = CloudinarySigner.sign(
                Map.of("folder", folder, "timestamp", String.valueOf(timestamp)), props.apiSecret());
        return new UploadSignature(
                "https://api.cloudinary.com/v1_1/" + props.cloudName() + "/auto/upload",
                props.cloudName(), props.apiKey(), timestamp, folder, signature);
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

    /** A file to delete: its public_id and Cloudinary resource type ("image" or "video"; audio is "video"). */
    public record MediaRef(String publicId, String resourceType) {}

    private final java.net.http.HttpClient http = java.net.http.HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(10)).build();

    /**
     * Deletes one file with a signed Admin API call. Throws on failure so the background job
     * that called it is retried. "not found" counts as done: deleting twice is harmless
     * (the job is idempotent), which matters because a job can run more than once.
     */
    public void destroy(MediaRef f) throws java.io.IOException, InterruptedException {
        if (!props.enabled()) return;
        long ts = Instant.now().getEpochSecond();
        Map<String, String> signed = Map.of("public_id", f.publicId(), "timestamp", String.valueOf(ts), "invalidate", "true");
        var params = new java.util.TreeMap<String, String>(signed);
        params.put("signature", CloudinarySigner.sign(signed, props.apiSecret()));
        params.put("api_key", props.apiKey());
        String body = params.entrySet().stream()
                .map(e -> e.getKey() + "=" + java.net.URLEncoder.encode(e.getValue(), java.nio.charset.StandardCharsets.UTF_8))
                .collect(java.util.stream.Collectors.joining("&"));
        var req = java.net.http.HttpRequest.newBuilder(java.net.URI.create(
                        "https://api.cloudinary.com/v1_1/" + props.cloudName() + "/" + f.resourceType() + "/destroy"))
                .timeout(java.time.Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(body)).build();
        var res = http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200 || !(res.body().contains("\"ok\"") || res.body().contains("not found"))) {
            throw new java.io.IOException("Cloudinary destroy " + res.statusCode() + ": " + res.body());
        }
    }
}
