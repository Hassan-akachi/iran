package com.iran.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Typed settings from application.yml (iran.jwt.*).
 * secret      at least 32 characters; set JWT_SECRET in production, never commit it
 * accessTtl   how long an access token works (short: 15 minutes)
 * refreshTtl  how long a refresh token works (long: 30 days)
 */
@ConfigurationProperties("iran.jwt")
public record JwtProperties(String secret, Duration accessTtl, Duration refreshTtl) {}
