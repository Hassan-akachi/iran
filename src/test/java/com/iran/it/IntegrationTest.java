package com.iran.it;

import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;

/**
 * Base for integration tests: the real application (HTTP, security, Flyway, JPA, SQL) against a
 * real PostgreSQL 16 in Docker. Unit tests prove the rules; these prove the wiring: migrations,
 * constraints, cascades, transactions and SQL that only Postgres can check.
 *
 * One container for the whole test run (started once, shared by every class) and Spring's
 * context cache keep this fast. Skipped where there's no Docker; GitHub Actions has it.
 */
@Tag("integration")
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "iran.reminders.enabled=false",
        "iran.geo.enabled=false",
        "iran.mail.digest-enabled=false",
        "iran.rate-limit.enabled=false",
        "iran.jobs.poll=1h",            // tests run the job worker by hand
        "iran.cache=local",
})
public abstract class IntegrationTest {

    static final PostgreSQLContainer<?> DB = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        if (org.testcontainers.DockerClientFactory.instance().isDockerAvailable()) DB.start();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", DB::getJdbcUrl);
        r.add("spring.datasource.username", DB::getUsername);
        r.add("spring.datasource.password", DB::getPassword);
    }

    @Autowired
    protected TestRestTemplate http;

    protected static final ParameterizedTypeReference<Map<String, Object>> JSON = new ParameterizedTypeReference<>() {};

    /** Registers a fresh user and returns their access token. */
    protected String newUser(String name) {
        String email = name.toLowerCase().replace(' ', '.') + "+" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        var res = http.exchange("/api/v1/auth/register", HttpMethod.POST, new HttpEntity<>(Map.of(
                "email", email, "password", "Password123!", "displayName", name, "acceptTerms", true)), JSON);
        if (res.getStatusCode() != HttpStatus.CREATED) throw new AssertionError("register: " + res);
        return (String) res.getBody().get("accessToken");
    }

    protected ResponseEntity<Map<String, Object>> call(HttpMethod method, String path, String token, Object body) {
        HttpHeaders h = new HttpHeaders();
        if (token != null) h.setBearerAuth(token);
        h.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange(path, method, new HttpEntity<>(body, h), JSON);
    }

    protected Map<String, Object> ok(ResponseEntity<Map<String, Object>> res) {
        if (!res.getStatusCode().is2xxSuccessful()) throw new AssertionError(res.getStatusCode() + " " + res.getBody());
        return res.getBody();
    }

    protected String createFamily(String token, String name) {
        return (String) ok(call(HttpMethod.POST, "/api/v1/families", token, Map.of("name", name))).get("id");
    }

    protected String addPerson(String token, String familyId, String firstName) {
        return (String) ok(call(HttpMethod.POST, "/api/v1/families/" + familyId + "/persons", token,
                Map.of("firstName", firstName, "lastName", "Ògúnlèyé"))).get("id");
    }
}
