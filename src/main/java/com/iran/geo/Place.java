package com.iran.geo;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

/** A cached place: name → coordinates. Shared by every family (a town is where it is). */
@Entity
@Table(name = "places")
@Getter
@Setter
@NoArgsConstructor
public class Place {

    public enum Status { PENDING, FOUND, NOT_FOUND }

    @Id
    @Column(name = "place_key", length = 160)
    private String key;

    @Column(nullable = false, length = 160)
    private String query;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.PENDING;

    private Double lat;
    private Double lng;

    @Column(length = 200)
    private String label;

    @Column(name = "country_code", length = 2)
    private String countryCode;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();
}
