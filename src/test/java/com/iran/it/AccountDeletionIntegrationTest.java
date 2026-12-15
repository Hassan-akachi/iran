package com.iran.it;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AccountDeletionIntegrationTest extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void deletingAnAccountRemovesTheirFamilyAndQueuesTheirFiles() {
        String ada = newUser("Ada Leaving");
        String family = createFamily(ada, "Alone");
        addPerson(ada, family, "Grandpa");
        String memory = (String) ok(call(HttpMethod.POST, "/api/v1/families/" + family + "/memories", ada,
                Map.of("scope", "FAMILY", "title", "Reunion"))).get("id");
        // A media row as if a photo had been uploaded (uploads go to Cloudinary, not tested here).
        jdbc.update("INSERT INTO memory_media (id, memory_id, kind, public_id, url, position) VALUES (?, ?, 'PHOTO', ?, ?, 0)",
                UUID.randomUUID(), UUID.fromString(memory), "iran/families/" + family + "/x", "https://example.com/x.jpg");

        var wrong = call(HttpMethod.POST, "/api/v1/me/delete", ada, Map.of("password", "nope", "confirm", "DELETE"));
        assertThat(wrong.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        var res = call(HttpMethod.POST, "/api/v1/me/delete", ada, Map.of("password", "Password123!", "confirm", "DELETE"));
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM families WHERE id = ?", Integer.class, UUID.fromString(family))).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM persons WHERE family_id = ?", Integer.class, UUID.fromString(family))).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM outbox_jobs WHERE kind = 'media.delete' AND payload->>'publicId' = ?",
                Integer.class, "iran/families/" + family + "/x")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM account_deletions", Integer.class)).isPositive();
    }

    @Test
    void ownershipPassesToTheNextMember() {
        String owner = newUser("Owner Leaving");
        String family = createFamily(owner, "Continues");
        String code = (String) ok(call(HttpMethod.POST, "/api/v1/families/" + family + "/invites", owner,
                Map.of("role", "ADMIN"))).get("code");
        String cousin = newUser("Cousin Staying");
        ok(call(HttpMethod.POST, "/api/v1/invites/" + code + "/accept", cousin, Map.of()));

        assertThat(call(HttpMethod.POST, "/api/v1/me/delete", owner, Map.of("password", "Password123!", "confirm", "DELETE"))
                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        Map<String, Object> f = ok(call(HttpMethod.GET, "/api/v1/families/" + family, cousin, null));
        assertThat(f.get("myRole")).isEqualTo("OWNER");
    }
}
