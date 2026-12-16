package com.iran.jobs;

import com.fasterxml.jackson.databind.JsonNode;
import com.iran.media.CloudinaryService;
import com.iran.media.CloudinaryService.MediaRef;
import org.springframework.stereotype.Component;

import java.util.Collection;

/** Deletes a file from Cloudinary after the database rows that used it are gone. */
@Component
public class MediaDeleteJob implements JobHandler {

    public static final String KIND = "media.delete";

    private final CloudinaryService cloudinary;

    public MediaDeleteJob(CloudinaryService cloudinary) {
        this.cloudinary = cloudinary;
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    public void handle(JsonNode p) throws Exception {
        // "type" is missing from jobs queued before V19: those files were public uploads.
        String type = p.hasNonNull("type") ? p.get("type").asText() : CloudinaryService.PUBLIC;
        cloudinary.destroy(new MediaRef(p.get("publicId").asText(), p.get("resourceType").asText(), type));
    }

    /** Queue deletions (inside the caller's transaction). */
    public static void enqueue(Outbox outbox, Collection<MediaRef> files) {
        for (MediaRef f : files) {
            if (f.publicId() != null && !f.publicId().isBlank()) outbox.enqueue(KIND, f);
        }
    }

    /** Cloudinary keeps photos under "image"; videos and audio under "video". */
    public static String resourceType(String mediaKind) {
        return "PHOTO".equals(mediaKind) ? "image" : "video";
    }
}
