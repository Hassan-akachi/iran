package com.iran.it;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DuesAndRemembranceIntegrationTest extends IntegrationTest {

    @Test
    @SuppressWarnings("unchecked")
    void treasurerRecordsPaymentsAndTotalsAddUp() {
        String owner = newUser("Treasurer");
        String family = createFamily(owner, "Dues");
        String a = addPerson(owner, family, "Bisi");
        String b = addPerson(owner, family, "Kunle");
        String base = "/api/v1/families/" + family + "/dues";

        Map<String, Object> dues = ok(call(HttpMethod.POST, base, owner, Map.of(
                "title", "Reunion levy", "amountMinor", 2_000_000, "payerIds", List.of(a, b))));
        String id = (String) dues.get("id");
        assertThat(((Number) dues.get("expectedMinor")).longValue()).isEqualTo(4_000_000);

        ok(call(HttpMethod.POST, base + "/" + id + "/payments", owner,
                Map.of("personId", a, "amountMinor", 2_000_000, "paidOn", "2026-12-01", "method", "TRANSFER")));
        Map<String, Object> after = ok(call(HttpMethod.POST, base + "/" + id + "/payments", owner,
                Map.of("personId", b, "amountMinor", 500_000, "paidOn", "2026-12-02", "method", "CASH")));
        assertThat(((Number) after.get("collectedMinor")).longValue()).isEqualTo(2_500_000);
        assertThat(after.get("paidCount")).isEqualTo(1);
        var statuses = ((List<Map<String, Object>>) after.get("payers")).stream().map(p -> p.get("status")).toList();
        assertThat(statuses).containsExactlyInAnyOrder("PAID", "PART");

        // Can't take Kunle off the list while his payment is recorded.
        var removed = call(HttpMethod.PUT, base + "/" + id, owner, Map.of(
                "title", "Reunion levy", "amountMinor", 2_000_000, "payerIds", List.of(a)));
        assertThat(removed.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Someone not on the list can't be recorded as paying.
        String c = addPerson(owner, family, "Stranger");
        assertThat(call(HttpMethod.POST, base + "/" + id + "/payments", owner,
                Map.of("personId", c, "amountMinor", 100, "paidOn", "2026-12-02")).getStatusCode())
                .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    @SuppressWarnings("unchecked")
    void candlesAndTributesOnlyForTheDeparted() {
        String owner = newUser("Remembering");
        String family = createFamily(owner, "Memory");
        String living = addPerson(owner, family, "Alive");
        String pa = (String) ok(call(HttpMethod.POST, "/api/v1/families/" + family + "/persons", owner,
                Map.of("firstName", "Pa", "deathDate", "2009-02-03", "living", false))).get("id");
        String path = "/api/v1/families/" + family + "/persons/";

        assertThat(call(HttpMethod.POST, path + living + "/remembrance/tributes", owner, Map.of()).getStatusCode())
                .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        ok(call(HttpMethod.POST, path + pa + "/remembrance/tributes", owner, Map.of()));
        ok(call(HttpMethod.POST, path + pa + "/remembrance/tributes", owner, Map.of())); // same day: counted once
        Map<String, Object> r = ok(call(HttpMethod.POST, path + pa + "/remembrance/tributes", owner,
                Map.of("message", "We miss your stories, Baba.")));
        assertThat(r.get("candles")).isEqualTo(2);
        assertThat(r.get("litByMeToday")).isEqualTo(true);
        assertThat((List<Map<String, Object>>) r.get("tributes")).extracting(t -> t.get("message"))
                .containsExactly("We miss your stories, Baba.");
    }
}
