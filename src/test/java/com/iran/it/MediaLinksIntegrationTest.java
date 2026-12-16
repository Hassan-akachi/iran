package com.iran.it;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Memory files through real HTTP: the API hands out signed links, never Cloudinary addresses;
 * a link opens without a token, redirects to a signed Cloudinary address, and stops working
 * when anything in it is changed. Cloudinary itself is not called (a made-up account).
 */
@TestPropertySource(properties = {
        "iran.cloudinary.cloud-name=demo",
        "iran.cloudinary.api-key=test-key",
        "iran.cloudinary.api-secret=test-secret-not-real",
        "iran.media.protect-batch=0",
})
class MediaLinksIntegrationTest extends IntegrationTest {

    @LocalServerPort
    int port;

    final HttpClient browser = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    @Test
    @SuppressWarnings("unchecked")
    void readersGetShortLivedLinksThatRedirectToProtectedFiles() throws Exception {
        String owner = newUser("Pa");
        String family = createFamily(owner, "Ògúnlèyé");
        String base = "/api/v1/families/" + family;

        var sig = ok(call(HttpMethod.POST, base + "/uploads/signature?protected=true", owner, null));
        assertThat(sig.get("type")).isEqualTo("authenticated");

        String folder = "iran/" + family;
        var created = ok(call(HttpMethod.POST, base + "/memories", owner, Map.of("scope", "FAMILY", "title", "Wedding",
                "media", List.of(
                        Map.of("publicId", folder + "/new", "kind", "PHOTO", "delivery", "authenticated"),
                        Map.of("publicId", folder + "/old", "kind", "PHOTO"),          // an older app
                        Map.of("publicId", folder + "/voice", "kind", "AUDIO", "delivery", "authenticated")))));
        var media = (List<Map<String, Object>>) created.get("media");

        String full = (String) media.get(0).get("url");
        assertThat(full).startsWith("http://localhost:" + port + "/api/v1/media/").contains("/full?e=").doesNotContain("cloudinary");
        assertThat((String) media.get(0).get("thumbnailUrl")).contains("/thumb?e=");
        assertThat(media.get(2).get("thumbnailUrl")).isNull();   // voice notes have no picture

        // No token needed: the signature is the permission.
        var res = get(full);
        assertThat(res.statusCode()).isEqualTo(302);
        String location = res.headers().firstValue("Location").orElseThrow();
        assertThat(location).startsWith("https://res.cloudinary.com/demo/image/authenticated/s--").endsWith("/f_auto,q_auto/" + folder + "/new");
        assertThat(res.headers().firstValue("Cache-Control").orElseThrow()).startsWith("private, max-age=");

        assertThat(get(full + "&w=250&eco=1").headers().firstValue("Location").orElseThrow())
                .contains("/c_limit,w_300,f_auto,q_auto:eco/");
        assertThat(get((String) media.get(1).get("url")).headers().firstValue("Location").orElseThrow())
                .startsWith("https://res.cloudinary.com/demo/image/upload/");     // until MediaProtectJob moves it

        // Change anything and it stops working.
        assertThat(get(full.replaceAll("s=[^&]+", "s=AAAAAAAAAAAAAAAAAAAAAA")).statusCode()).isEqualTo(403);
        assertThat(get(full.replace("/full?", "/thumb?")).statusCode()).isEqualTo(403);
        String other = (String) media.get(1).get("url");
        assertThat(get(other.replaceAll("s=[^&]+", full.replaceAll(".*(s=[^&]+).*", "$1"))).statusCode()).isEqualTo(403);
        assertThat(get(full.replaceAll("e=\\d+", "e=1")).statusCode()).isEqualTo(403);   // expiry is signed too

        // Editing the memory sends the files back without "delivery" (as the app does): they stay protected.
        var edited = ok(call(HttpMethod.PUT, base + "/memories/" + created.get("id"), owner, Map.of("scope", "FAMILY",
                "title", "Wedding day", "version", created.get("version"),
                "media", List.of(Map.of("publicId", folder + "/new", "kind", "PHOTO")))));
        String again = (String) ((List<Map<String, Object>>) edited.get("media")).get(0).get("url");
        assertThat(get(again).headers().firstValue("Location").orElseThrow()).contains("/image/authenticated/");
        full = again;

        // Deleting the memory deletes the file row: the old link finds nothing.
        assertThat(call(HttpMethod.DELETE, base + "/memories/" + created.get("id"), owner, null).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(get(full).statusCode()).isEqualTo(404);
    }

    @Test
    void filesFromAnotherFamilyAreRefused() {
        String owner = newUser("Mama");
        String family = createFamily(owner, "Adé");
        var res = call(HttpMethod.POST, "/api/v1/families/" + family + "/memories", owner, Map.of("scope", "FAMILY", "title", "x",
                "media", List.of(Map.of("publicId", "iran/someone-else/photo", "kind", "PHOTO", "delivery", "authenticated"))));
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        var bad = call(HttpMethod.POST, "/api/v1/families/" + family + "/memories", owner, Map.of("scope", "FAMILY", "title", "x",
                "media", List.of(Map.of("publicId", "iran/" + family + "/p", "kind", "PHOTO", "delivery", "private"))));
        assertThat(bad.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private HttpResponse<Void> get(String url) throws Exception {
        return browser.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.discarding());
    }
}
