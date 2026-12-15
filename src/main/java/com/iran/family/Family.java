package com.iran.family;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/** One family space, e.g. "Ogunleye family". Everything else belongs to a family. */
@Entity
@EntityListeners(com.iran.cache.GraphCacheEvictor.class)
@Table(name = "families")
@Getter
@Setter
@NoArgsConstructor
public class Family {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 120)
    private String name;

    /** "A family" can be a clan, a lineage or one household. */
    @Column(length = 2000)
    private String description;

    @Column(name = "origin_location", length = 160)
    private String originLocation;

    @Column(length = 200)
    private String motto;

    @Column(name = "logo_public_id", length = 255)
    private String logoPublicId;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    public Family(String name) {
        this.name = name;
    }
}
