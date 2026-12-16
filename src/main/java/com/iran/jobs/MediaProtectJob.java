package com.iran.jobs;

import com.iran.media.CloudinaryProperties;
import com.iran.media.CloudinaryService;
import com.iran.media.CloudinaryService.MediaRef;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Moves memory files uploaded before V19 (public "upload" type) to "authenticated", a small
 * batch every few minutes, so the old public addresses stop working. Cloudinary calls this a
 * rename: same public_id, new type. If a call fails the row stays "upload" and the next run
 * tries again; until then, readers still get signed links, they just point at the public copy.
 */
@Component
public class MediaProtectJob {

    private static final Logger log = LoggerFactory.getLogger(MediaProtectJob.class);

    private final JdbcTemplate jdbc;
    private final CloudinaryService cloudinary;
    private final CloudinaryProperties props;
    private final int batch;

    public MediaProtectJob(JdbcTemplate jdbc, CloudinaryService cloudinary, CloudinaryProperties props,
                           @Value("${iran.media.protect-batch:20}") int batch) {
        this.jdbc = jdbc;
        this.cloudinary = cloudinary;
        this.props = props;
        this.batch = batch;
    }

    @Scheduled(fixedDelayString = "${iran.media.protect-every-ms:300000}", initialDelayString = "${iran.media.protect-first-ms:60000}")
    public void run() {
        if (!props.enabled() || batch <= 0) return;
        List<MediaRef> files = jdbc.query("""
                SELECT DISTINCT public_id, kind FROM memory_media WHERE delivery = 'upload' LIMIT ?""",
                (rs, i) -> new MediaRef(rs.getString(1), MediaDeleteJob.resourceType(rs.getString(2))), batch);
        int moved = 0;
        for (MediaRef f : files) {
            try {
                cloudinary.protect(f);
                jdbc.update("UPDATE memory_media SET delivery = 'authenticated' WHERE public_id = ?", f.publicId());
                moved++;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.warn("Could not protect {} yet: {}", f.publicId(), e.getMessage());
            }
        }
        if (!files.isEmpty()) log.info("Protected {} of {} public memory files", moved, files.size());
    }
}
