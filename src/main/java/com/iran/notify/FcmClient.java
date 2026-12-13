package com.iran.notify;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

/**
 * Sends push notifications with the Firebase Cloud Messaging HTTP v1 API, using only the JDK's
 * HttpClient and the Nimbus JOSE library we already have (from Spring Security). No Firebase SDK:
 * it would pull in dozens of Google libraries, too heavy for a 512 MB server.
 *
 * How Google auth works for a server (OAuth 2.0 "JWT bearer" flow):
 *   1. sign a short JWT with the service account's private key (RS256)
 *   2. swap it at Google's token endpoint for an access token (valid ~1 hour, cached here)
 *   3. call FCM with "Authorization: Bearer <access token>"
 */
@Component
public class FcmClient {

    public enum Result { SENT, INVALID_TOKEN, REJECTED }

    static final String SCOPE = "https://www.googleapis.com/auth/firebase.messaging";
    private static final Logger log = LoggerFactory.getLogger(FcmClient.class);

    private final FcmProperties props;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private ServiceAccount account;
    private String accessToken;
    private Instant accessTokenExpires = Instant.EPOCH;

    record ServiceAccount(String clientEmail, PrivateKey privateKey, String tokenUri, String projectId) {}

    public FcmClient(FcmProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
    }

    public boolean enabled() {
        return props.serviceAccount() != null && !props.serviceAccount().isBlank();
    }

    /**
     * Sends one notification. Returns INVALID_TOKEN when the device is gone (remove it),
     * REJECTED for other permanent problems. Throws for temporary problems, so the queue retries.
     */
    public Result send(String deviceToken, String title, String body, Map<String, String> data) {
        ServiceAccount sa = account();
        String projectId = props.projectId() == null || props.projectId().isBlank() ? sa.projectId() : props.projectId();
        Map<String, Object> message = Map.of("message", Map.of(
                "token", deviceToken,
                "notification", Map.of("title", title, "body", body == null ? "" : body),
                "data", data,
                "android", Map.of("priority", "high")));
        try {
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create("https://fcm.googleapis.com/v1/projects/" + projectId + "/messages:send"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + accessToken(sa))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(message)))
                    .build();
            HttpResponse<String> res = http.send(request, HttpResponse.BodyHandlers.ofString());
            int status = res.statusCode();
            if (status == 200) return Result.SENT;
            if (status == 404 || res.body().contains("UNREGISTERED")
                    || (status == 400 && res.body().contains("registration token"))) {
                return Result.INVALID_TOKEN;
            }
            if (status == 401) {
                synchronized (this) { accessToken = null; } // stale token: fetch a new one on retry
                throw new IllegalStateException("FCM rejected our credentials (401)");
            }
            if (status == 429 || status >= 500) throw new IllegalStateException("FCM temporarily unavailable: " + status);
            log.warn("FCM rejected a message ({}): {}", status, res.body());
            return Result.REJECTED;
        } catch (IOException e) {
            throw new IllegalStateException("Could not reach FCM", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while sending to FCM", e);
        }
    }

    /** Cached for ~1 hour; refreshed a minute before it expires. */
    private synchronized String accessToken(ServiceAccount sa) throws IOException, InterruptedException {
        if (accessToken != null && Instant.now().isBefore(accessTokenExpires.minusSeconds(60))) return accessToken;
        String assertion = buildAssertion(sa.clientEmail(), sa.tokenUri(), sa.privateKey(), Instant.now());
        String form = "grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer", StandardCharsets.UTF_8)
                + "&assertion=" + URLEncoder.encode(assertion, StandardCharsets.UTF_8);
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create(sa.tokenUri()))
                        .timeout(Duration.ofSeconds(15))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(form))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new IllegalStateException("Google token endpoint said " + res.statusCode());
        JsonNode json = mapper.readTree(res.body());
        accessToken = json.get("access_token").asText();
        accessTokenExpires = Instant.now().plusSeconds(json.path("expires_in").asLong(3600));
        return accessToken;
    }

    /** The signed JWT we trade for an access token. Static so it can be unit-tested with a throwaway key. */
    static String buildAssertion(String clientEmail, String tokenUri, PrivateKey key, Instant now) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(clientEmail)
                .audience(tokenUri)
                .claim("scope", SCOPE)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(3600)))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT).build(), claims);
        try {
            jwt.sign(new RSASSASigner(key));
        } catch (JOSEException e) {
            throw new IllegalStateException("Could not sign the FCM assertion", e);
        }
        return jwt.serialize();
    }

    private synchronized ServiceAccount account() {
        if (account != null) return account;
        try {
            String raw = props.serviceAccount().trim();
            String json = raw.startsWith("{") ? raw : new String(Base64.getDecoder().decode(raw), StandardCharsets.UTF_8);
            JsonNode node = mapper.readTree(json);
            account = new ServiceAccount(
                    node.get("client_email").asText(),
                    parsePrivateKey(node.get("private_key").asText()),
                    node.path("token_uri").asText("https://oauth2.googleapis.com/token"),
                    node.path("project_id").asText());
            return account;
        } catch (Exception e) {
            throw new IllegalStateException("FCM_SERVICE_ACCOUNT is not a valid Firebase service-account JSON", e);
        }
    }

    /** "-----BEGIN PRIVATE KEY----- ... -----END PRIVATE KEY-----" (PKCS#8) → PrivateKey. */
    static PrivateKey parsePrivateKey(String pem) throws Exception {
        String base64 = pem.replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replace("\\n", "")
                .replaceAll("\\s", "");
        byte[] der = Base64.getDecoder().decode(base64);
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    }
}
