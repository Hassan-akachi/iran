package com.iran.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MailConfig {

    /** Where links in emails point (the web app, or the API host while there is no web app). */
    public record MailSettings(boolean enabled, String from, String publicUrl, String appUrl) {}

    @Bean
    MailSettings mailSettings(@Value("${spring.mail.host:}") String host,
                              @Value("${iran.mail.from:Ìran <no-reply@example.com>}") String from,
                              @Value("${iran.public-url:http://localhost:8080}") String publicUrl,
                              @Value("${iran.app-url:${iran.public-url:http://localhost:8080}}") String appUrl) {
        return new MailSettings(!host.isBlank(), from, publicUrl, appUrl);
    }

    @Bean
    Unsubscribe unsubscribe(@Value("${iran.jwt.secret}") String secret) {
        return new Unsubscribe(secret);
    }
}
