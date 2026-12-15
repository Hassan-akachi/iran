package com.iran.mail;

import com.iran.mail.EmailTemplates.DigestItem;
import com.iran.mail.EmailTemplates.FamilyDigest;
import com.iran.mail.Unsubscribe.Kind;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTest {

    final Unsubscribe unsub = new Unsubscribe("test-secret-at-least-32-characters-long!!");
    final UUID ada = UUID.fromString("00000000-0000-0000-0000-00000000000a");

    @Test
    void unsubscribeLinksAreSignedPerUserAndKind() {
        String s = unsub.sign(ada, Kind.DIGEST);
        assertThat(unsub.verify(ada, Kind.DIGEST, s)).isTrue();
        assertThat(unsub.verify(ada, Kind.REMINDERS, s)).isFalse();          // can't reuse for the other list
        assertThat(unsub.verify(UUID.randomUUID(), Kind.DIGEST, s)).isFalse(); // can't unsubscribe someone else
        assertThat(unsub.verify(ada, Kind.DIGEST, null)).isFalse();
        assertThat(new Unsubscribe("another-secret-at-least-32-characters!!").verify(ada, Kind.DIGEST, s)).isFalse();
        assertThat(unsub.url("https://api.example.com/", ada, Kind.DIGEST))
                .startsWith("https://api.example.com/email/unsubscribe?u=" + ada + "&k=digest&s=");
    }

    @Test
    void digestEscapesUserTextAndSkipsQuietFamilies() {
        var busy = new FamilyDigest("<b>Ògúnlèyé</b>",
                List.of(new DigestItem(LocalDate.of(2026, 12, 20), "Tolu turns 36", "Birthday")),
                2, List.of("Mama's \"jollof\" & stew"), 1);
        var quiet = new FamilyDigest("Quiet", List.of(), 0, List.of(), 0);
        var m = EmailTemplates.digest("ada@example.com", "Ada Ògúnlèyé", List.of(busy, quiet), "https://app", "https://u");

        assertThat(m.subject()).isEqualTo("This week in the <b>Ògúnlèyé</b> family"); // subject is plain text
        assertThat(m.html()).contains("&lt;b&gt;Ògúnlèyé&lt;/b&gt;").doesNotContain("<b>Ògúnlèyé</b>");
        assertThat(m.html()).contains("Mama&#39;s &quot;jollof&quot; &amp; stew");
        assertThat(m.html()).contains("Sun 20 Dec").contains("2 new memories").contains("1 person added");
        assertThat(m.html()).doesNotContain("Quiet");
        assertThat(m.text()).contains("Ẹ n lẹ, Ada.").contains("Stop the weekly digest: https://u");
        assertThat(m.unsubscribeUrl()).isEqualTo("https://u");
    }

    @Test
    void reminderEmail() {
        var m = EmailTemplates.reminder("ada@example.com", "Tolu's birthday is tomorrow", "Tolu turns 36", "https://app", "https://u");
        assertThat(m.subject()).isEqualTo("Tolu's birthday is tomorrow");
        assertThat(m.html()).contains("Tolu&#39;s birthday is tomorrow").contains("email reminders");
    }
}
