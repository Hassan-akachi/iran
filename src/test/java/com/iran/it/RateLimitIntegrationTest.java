package com.iran.it;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@TestPropertySource(properties = "iran.rate-limit.enabled=true")
class RateLimitIntegrationTest extends IntegrationTest {

    @Test
    void theEleventhLoginInAMinuteIsRefused() {
        var body = Map.of("email", "nobody@example.com", "password", "wrong-password");
        for (int i = 0; i < 10; i++) {
            assertThat(call(HttpMethod.POST, "/api/v1/auth/login", null, body).getStatusCode()).isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        }
        var refused = call(HttpMethod.POST, "/api/v1/auth/login", null, body);
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(refused.getHeaders().getFirst("Retry-After")).isNotBlank();
    }
}
