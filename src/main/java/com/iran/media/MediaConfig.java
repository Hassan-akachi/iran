package com.iran.media;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

@Configuration
@EnableConfigurationProperties(CloudinaryProperties.class)
public class MediaConfig {

    /** iran.media.link-ttl (MEDIA_LINK_TTL): how long a media link works, 60 minutes by default. */
    @Bean
    MediaLinks mediaLinks(@Value("${iran.jwt.secret}") String secret,
                          @Value("${iran.media.link-ttl:60m}") Duration ttl) {
        return new MediaLinks(secret, ttl, Clock.systemUTC());
    }
}
