package com.iran.media;

import com.iran.media.CloudinaryService.Variant;
import com.iran.memory.MemoryMediaRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

/**
 * Opens a memory file from a signed link: GET /api/v1/media/{id}/{full|thumb}?e=..&s=..
 *
 * No login here, on purpose: image widgets, video players and the PDF printer can't send our
 * token. The signature IS the permission (see MediaLinks). When it checks out, we answer
 * "302 Found" with a Cloudinary address that only our API secret can make, and the phone
 * downloads the file from Cloudinary's CDN directly, so big videos never pass through our server.
 *
 * Optional, unsigned: w (100..2000, rounded up to 100) and eco=1, for the app's data saver.
 * They only change the size and quality of a file the link already allows.
 */
@RestController
@RequestMapping("/api/v1/media")
public class MediaController {

    private final MediaLinks links;
    private final MemoryMediaRepository media;
    private final CloudinaryService cloudinary;

    public MediaController(MediaLinks links, MemoryMediaRepository media, CloudinaryService cloudinary) {
        this.links = links;
        this.media = media;
        this.cloudinary = cloudinary;
    }

    @GetMapping("/{mediaId}/{variant}")
    public ResponseEntity<Void> open(@PathVariable UUID mediaId, @PathVariable String variant,
                                     @RequestParam("e") long expires, @RequestParam("s") String signature,
                                     @RequestParam(name = "w", required = false) Integer width,
                                     @RequestParam(name = "eco", defaultValue = "false") boolean eco) {
        Variant v = MediaLinks.variant(variant);
        if (v == null) return ResponseEntity.notFound().build();
        switch (links.check(mediaId, v, expires, signature)) {
            case BAD_SIGNATURE -> { return ResponseEntity.status(HttpStatus.FORBIDDEN).build(); }
            case EXPIRED -> { return ResponseEntity.status(HttpStatus.GONE).build(); }  // the app reloads the memory
            case OK -> { }
        }
        return media.findById(mediaId)
                .<ResponseEntity<Void>>map(m -> ResponseEntity.status(HttpStatus.FOUND)
                        .location(URI.create(cloudinary.deliveryUrl(m.getKind(), m.getPublicId(), m.getDelivery(),
                                v, MediaLinks.width(width), eco)))
                        // Private: shared caches must not keep it. No longer than the link lives.
                        .header(HttpHeaders.CACHE_CONTROL, "private, max-age=" + links.secondsLeft(expires))
                        .header("Referrer-Policy", "no-referrer")
                        .build())
                .orElseGet(() -> ResponseEntity.notFound().build());   // the memory or file was deleted
    }
}
