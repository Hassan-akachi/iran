package com.iran.media;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * iran.cloudinary.* in application.yml, from CLOUDINARY_CLOUD_NAME / _API_KEY / _API_SECRET.
 * Leave them empty and the API still works: memories just can't have photos.
 */
@ConfigurationProperties("iran.cloudinary")
public record CloudinaryProperties(String cloudName, String apiKey, String apiSecret) {

    public boolean enabled() {
        return notBlank(cloudName) && notBlank(apiKey) && notBlank(apiSecret);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
