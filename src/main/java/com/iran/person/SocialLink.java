package com.iran.person;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** One row of person_social_links. @Embeddable = a value inside Person, not an entity of its own. */
@Embeddable
@Getter
@NoArgsConstructor
public class SocialLink {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SocialPlatform platform;

    @Column(nullable = false, length = 500)
    private String url;

    public SocialLink(SocialPlatform platform, String url) {
        this.platform = platform;
        this.url = url;
    }
}
