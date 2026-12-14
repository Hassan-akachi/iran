package com.iran.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * CORS: browsers block Flutter web (a different origin) from calling this API
 * unless we list its origin here. Mobile apps are not affected by CORS.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${iran.cors.allowed-origins}")
    private String[] allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                // Lets the web app read the file name of downloads (GEDCOM export).
                .exposedHeaders("Content-Disposition");
    }
}
