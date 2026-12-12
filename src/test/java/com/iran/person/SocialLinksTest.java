package com.iran.person;

import org.junit.jupiter.api.Test;

import static com.iran.person.SocialPlatform.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SocialLinksTest {

    @Test
    void usernamesBecomeProfileLinks() {
        assertThat(SocialLinks.normalize(INSTAGRAM, "@tolu.dev")).isEqualTo("https://www.instagram.com/tolu.dev");
        assertThat(SocialLinks.normalize(X, "tolu")).isEqualTo("https://x.com/tolu");
        assertThat(SocialLinks.normalize(TIKTOK, "tolu")).isEqualTo("https://www.tiktok.com/@tolu");
        assertThat(SocialLinks.normalize(LINKEDIN, "tolu-ogunleye")).isEqualTo("https://www.linkedin.com/in/tolu-ogunleye");
    }

    @Test
    void whatsappUsesDigitsOnly() {
        assertThat(SocialLinks.normalize(WHATSAPP, "+234 803 123 4567")).isEqualTo("https://wa.me/2348031234567");
    }

    @Test
    void fullLinksAndWebsitesAreKept() {
        assertThat(SocialLinks.normalize(FACEBOOK, "https://www.facebook.com/tolu")).isEqualTo("https://www.facebook.com/tolu");
        assertThat(SocialLinks.normalize(WEBSITE, "tolu.dev")).isEqualTo("https://tolu.dev");
    }

    @Test
    void dangerousOrBrokenLinksAreRejected() {
        assertThatThrownBy(() -> SocialLinks.normalize(WEBSITE, "javascript://alert(1)")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SocialLinks.normalize(INSTAGRAM, "not a handle!")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SocialLinks.normalize(WHATSAPP, "123")).isInstanceOf(IllegalArgumentException.class);
    }
}
