package com.iran.it;

import com.iran.cache.CacheConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TreeAndCacheIntegrationTest extends IntegrationTest {

    @Autowired
    CacheManager caches;

    @Test
    @SuppressWarnings("unchecked")
    void buildATreeReadItFromCacheAndSeeEditsImmediately() {
        String ada = newUser("Ada Test");
        String family = createFamily(ada, "Ògúnlèyé");
        String pa = addPerson(ada, family, "Adewale");
        String son = addPerson(ada, family, "Segun");
        ok(call(HttpMethod.POST, "/api/v1/families/" + family + "/relationships", ada,
                Map.of("fromPersonId", pa, "toPersonId", son, "type", "PARENT_OF")));

        Map<String, Object> graph = ok(call(HttpMethod.GET, "/api/v1/families/" + family + "/graph", ada, null));
        assertThat((List<?>) graph.get("people")).hasSize(2);
        assertThat(graph.get("generations")).isEqualTo(2);

        // The response is now cached for this family...
        var cache = caches.getCache(CacheConfig.GRAPH);
        assertThat(cache.get(UUID.fromString(family))).isNotNull();

        // ...and an edit evicts it after commit, so the next read shows the change.
        ok(call(HttpMethod.PUT, "/api/v1/families/" + family + "/persons/" + son, ada,
                Map.of("firstName", "Ṣẹ́gun", "lastName", "Ògúnlèyé")));
        assertThat(cache.get(UUID.fromString(family))).isNull();
        Map<String, Object> after = ok(call(HttpMethod.GET, "/api/v1/families/" + family + "/graph", ada, null));
        assertThat(((List<Map<String, Object>>) after.get("people")).stream().map(p -> p.get("firstName")))
                .contains("Ṣẹ́gun");
    }

    @Test
    void outsidersGet404NotForbidden() {
        String ada = newUser("Ada Owner");
        String family = createFamily(ada, "Private");
        String stranger = newUser("Stranger");
        var res = call(HttpMethod.GET, "/api/v1/families/" + family + "/graph", stranger, null);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND); // doesn't reveal the family exists
        assertThat(call(HttpMethod.GET, "/api/v1/families/" + family + "/graph", null, null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void aParentCycleIsRefused() {
        String ada = newUser("Ada Cycle");
        String family = createFamily(ada, "Loop");
        String a = addPerson(ada, family, "A");
        String b = addPerson(ada, family, "B");
        ok(call(HttpMethod.POST, "/api/v1/families/" + family + "/relationships", ada,
                Map.of("fromPersonId", a, "toPersonId", b, "type", "PARENT_OF")));
        var res = call(HttpMethod.POST, "/api/v1/families/" + family + "/relationships", ada,
                Map.of("fromPersonId", b, "toPersonId", a, "type", "PARENT_OF"));
        assertThat(res.getStatusCode().is4xxClientError()).isTrue();
    }
}
