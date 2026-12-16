package com.iran.it;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Memory privacy through real HTTP, security and SQL: the feed, a single memory, album counts,
 * the preview, and who may change an audience.
 *
 *   Pa ══ Mama → Segun        Cousin (on the tree, no relation drawn)
 */
class MemoryAudienceIntegrationTest extends IntegrationTest {

    @Test
    @SuppressWarnings("unchecked")
    void eachReaderSeesOnlyWhatWasSharedWithThem() {
        String paUser = newUser("Pa");
        String family = createFamily(paUser, "Ògúnlèyé");
        String base = "/api/v1/families/" + family;
        String pa = addPerson(paUser, family, "Adewale");
        String mama = addPerson(paUser, family, "Abike");
        String segun = addPerson(paUser, family, "Segun");
        String cousin = addPerson(paUser, family, "Wale");
        ok(call(HttpMethod.POST, base + "/relationships", paUser, Map.of("fromPersonId", pa, "toPersonId", mama, "type", "SPOUSE_OF")));
        ok(call(HttpMethod.POST, base + "/relationships", paUser, Map.of("fromPersonId", pa, "toPersonId", segun, "type", "PARENT_OF")));
        ok(call(HttpMethod.POST, base + "/relationships", paUser, Map.of("fromPersonId", mama, "toPersonId", segun, "type", "PARENT_OF")));
        ok(call(HttpMethod.PUT, base + "/members/me/person", paUser, Map.of("personId", pa)));

        String segunUser = join(paUser, base, segun, "EDITOR", "Segun");
        String cousinUser = join(paUser, base, cousin, "CONTRIBUTOR", "Wale");

        String everyone = memory(paUser, base, "Reunion", Map.of());
        String household = memory(paUser, base, "Sunday rice", Map.of("audience", "NUCLEAR"));   // anchor = Pa
        String forWale = memory(paUser, base, "For Wale", Map.of("audience", "PEOPLE", "viewerPersonIds", List.of(cousin)));
        // Tagging Segun says the memory is ABOUT him; it doesn't let him see it.
        String aboutSegun = memory(paUser, base, "Segun's surprise", Map.of("audience", "PEOPLE",
                "viewerPersonIds", List.of(mama), "scope", "PERSONAL", "personIds", List.of(segun)));

        assertThat(titles(paUser, base)).containsExactlyInAnyOrder("Reunion", "Sunday rice", "For Wale", "Segun's surprise");
        assertThat(titles(segunUser, base)).containsExactlyInAnyOrder("Reunion", "Sunday rice");
        assertThat(titles(cousinUser, base)).containsExactlyInAnyOrder("Reunion", "For Wale");

        // Hidden = missing: a direct link gives 404, the same as a memory that doesn't exist.
        assertThat(call(HttpMethod.GET, base + "/memories/" + aboutSegun, segunUser, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, base + "/memories/" + household, cousinUser, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        ok(call(HttpMethod.GET, base + "/memories/" + forWale, cousinUser, null));
        ok(call(HttpMethod.GET, base + "/memories/" + everyone, cousinUser, null));

        // An editor can fix a memory he can see, but can't widen who sees it.
        Map<String, Object> fix = new HashMap<>(Map.of("scope", "FAMILY", "title", "Sunday jollof rice"));
        ok(call(HttpMethod.PUT, base + "/memories/" + household, segunUser, fix));
        fix.put("audience", "FAMILY");
        assertThat(call(HttpMethod.PUT, base + "/memories/" + household, segunUser, fix).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        Map<String, Object> after = ok(call(HttpMethod.GET, base + "/memories/" + household, paUser, null));
        assertThat(after.get("audience")).isEqualTo("NUCLEAR");
        assertThat(after.get("title")).isEqualTo("Sunday jollof rice");

        // Later, Pa changes his mind: only Mama and Segun. Segun may not change it himself.
        Map<String, Object> narrow = Map.of("audience", "PEOPLE", "viewerPersonIds", List.of(mama));
        assertThat(call(HttpMethod.PUT, base + "/memories/" + household + "/audience", segunUser, narrow).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        Map<String, Object> changed = ok(call(HttpMethod.PUT, base + "/memories/" + household + "/audience", paUser, narrow));
        assertThat(changed.get("audience")).isEqualTo("PEOPLE");
        assertThat(changed.get("canChangeAudience")).isEqualTo(true);
        assertThat(titles(segunUser, base)).containsExactly("Reunion");

        // The preview names the household and says who has an account.
        Map<String, Object> preview = ok(call(HttpMethod.GET, base + "/memories/audience-preview?audience=NUCLEAR", paUser, null));
        List<Map<String, Object>> members = (List<Map<String, Object>>) preview.get("members");
        assertThat(members).extracting(m -> m.get("personId")).containsExactlyInAnyOrder(pa, mama, segun);
        assertThat(members).filteredOn(m -> m.get("personId").equals(mama)).extracting(m -> m.get("hasAccount")).containsExactly(false);
        assertThat(members).filteredOn(m -> m.get("personId").equals(segun)).extracting(m -> m.get("hasAccount")).containsExactly(true);
    }

    private String join(String admin, String base, String personId, String role, String name) {
        String code = (String) ok(call(HttpMethod.POST, base + "/invites", admin,
                Map.of("role", role, "personId", personId))).get("code");
        String token = newUser(name);
        ok(call(HttpMethod.POST, "/api/v1/invites/" + code + "/accept", token, null));
        return token;
    }

    private String memory(String token, String base, String title, Map<String, Object> extra) {
        Map<String, Object> body = new HashMap<>(Map.of("scope", "FAMILY", "title", title));
        body.putAll(extra);
        return (String) ok(call(HttpMethod.POST, base + "/memories", token, body)).get("id");
    }

    @SuppressWarnings("unchecked")
    private List<Object> titles(String token, String base) {
        List<Map<String, Object>> items = (List<Map<String, Object>>) ok(call(HttpMethod.GET, base + "/memories", token, null)).get("items");
        return items.stream().map(m -> m.get("title")).toList();
    }
}
