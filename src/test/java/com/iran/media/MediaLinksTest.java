package com.iran.media;

import com.iran.media.CloudinaryService.Variant;
import com.iran.media.MediaLinks.Check;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MediaLinksTest {

    static final UUID FILE = UUID.fromString("11111111-2222-3333-4444-555555555555");
    static final Instant NOON = Instant.parse("2026-12-16T12:00:00Z");

    static MediaLinks at(Instant now) {
        return new MediaLinks("a-test-secret-that-is-long-enough-1234567890", Duration.ofMinutes(60), Clock.fixed(now, ZoneOffset.UTC));
    }

    static long e(String path) {
        return Long.parseLong(path.replaceAll(".*[?&]e=(\\d+).*", "$1"));
    }

    static String s(String path) {
        return path.replaceAll(".*[?&]s=([^&]+).*", "$1");
    }

    @Test
    void aFreshLinkOpensOnlyTheFileItWasMadeFor() {
        MediaLinks links = at(NOON);
        String p = links.path(FILE, Variant.FULL);
        assertThat(p).startsWith("/api/v1/media/" + FILE + "/full?e=");
        assertThat(links.check(FILE, Variant.FULL, e(p), s(p))).isEqualTo(Check.OK);
        // Change the file, the size or the expiry and the signature no longer matches.
        assertThat(links.check(UUID.randomUUID(), Variant.FULL, e(p), s(p))).isEqualTo(Check.BAD_SIGNATURE);
        assertThat(links.check(FILE, Variant.THUMB, e(p), s(p))).isEqualTo(Check.BAD_SIGNATURE);
        assertThat(links.check(FILE, Variant.FULL, e(p) + 86_400, s(p))).isEqualTo(Check.BAD_SIGNATURE);
        assertThat(links.check(FILE, Variant.FULL, e(p), null)).isEqualTo(Check.BAD_SIGNATURE);
    }

    @Test
    void linksStopWorkingAfterAnHourOrSo() {
        String p = at(NOON).path(FILE, Variant.THUMB);
        assertThat(at(NOON.plus(Duration.ofMinutes(59))).check(FILE, Variant.THUMB, e(p), s(p))).isEqualTo(Check.OK);
        assertThat(at(NOON.plus(Duration.ofMinutes(76))).check(FILE, Variant.THUMB, e(p), s(p))).isEqualTo(Check.EXPIRED);
    }

    @Test
    void theSameLinkForFifteenMinutesSoPhotosStayCached() {
        Instant start = Instant.parse("2026-12-16T12:00:01Z");
        String first = at(start).path(FILE, Variant.FULL);
        assertThat(at(start.plus(Duration.ofMinutes(14))).path(FILE, Variant.FULL)).isEqualTo(first);
        assertThat(at(start.plus(Duration.ofMinutes(15))).path(FILE, Variant.FULL)).isNotEqualTo(first);
        // Never shorter than the hour promised.
        assertThat(e(first) - start.getEpochSecond()).isBetween(3600L, 3600L + 15 * 60);
    }

    @Test
    void anotherSecretMakesOtherSignatures() {
        String p = at(NOON).path(FILE, Variant.FULL);
        MediaLinks other = new MediaLinks("some-other-secret-that-is-long-enough-12345", Duration.ofMinutes(60),
                Clock.fixed(NOON, ZoneOffset.UTC));
        assertThat(other.check(FILE, Variant.FULL, e(p), s(p))).isEqualTo(Check.BAD_SIGNATURE);
    }

    @Test
    void dataSaverWidthsAreRoundedAndCapped() {
        assertThat(MediaLinks.width(null)).isNull();
        assertThat(MediaLinks.width(0)).isNull();
        assertThat(MediaLinks.width(1)).isEqualTo(100);
        assertThat(MediaLinks.width(201)).isEqualTo(300);
        assertThat(MediaLinks.width(99_999)).isEqualTo(2000);
    }

    @Test
    void baseUrlUsesHttpsBehindRendersProxy() {
        var req = new MockHttpServletRequest("GET", "/api/v1/families/x/memories");
        req.setScheme("http");
        req.addHeader("Host", "iran-9y74.onrender.com");
        req.addHeader("X-Forwarded-Proto", "https");
        assertThat(MediaLinks.baseUrl(req)).isEqualTo("https://iran-9y74.onrender.com");

        var odd = new MockHttpServletRequest("GET", "/");
        odd.setLocalName("localhost");
        odd.setLocalPort(8080);
        odd.addHeader("Host", "evil.com/<script>");
        odd.addHeader("X-Forwarded-Proto", "javascript");
        assertThat(MediaLinks.baseUrl(odd)).isEqualTo("http://localhost:8080");
    }
}
