package com.iran.memory;

import com.iran.media.CloudinaryService;
import com.iran.media.MediaKind;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** One photo, video or voice note attached to a memory. The file itself lives in Cloudinary. */
@Entity
@Table(name = "memory_media")
@Getter
@Setter
@NoArgsConstructor
public class MemoryMedia {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "memory_id", nullable = false)
    private UUID memoryId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MediaKind kind;

    @Column(name = "public_id", nullable = false, length = 255)
    private String publicId;

    @Column(nullable = false, length = 500)
    private String url;

    @Column(name = "thumbnail_url", length = 500)
    private String thumbnailUrl;

    @Column(nullable = false)
    private int position;

    /** Cloudinary delivery type: "upload" (public, before V19) or "authenticated" (signed only). */
    @Column(nullable = false, length = 16)
    private String delivery = CloudinaryService.PUBLIC;
}
