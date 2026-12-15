package com.iran.legal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LegalDocsTest {

    @Test
    void rendersTheSmallMarkdownSubset() {
        String html = LegalDocs.toHtml("Privacy", "# Title\n\nSome **bold** text\nwrapped.\n\n- one\n- [two](https://ndpc.gov.ng)\n\n## Next\nEnd.");
        assertThat(html).contains("<h1>Title</h1>", "<p>Some <strong>bold</strong> text wrapped.</p>",
                "<ul>\n<li>one</li>\n<li><a href=\"https://ndpc.gov.ng\">two</a></li>\n</ul>", "<h2>Next</h2>", "<p>End.</p>");
    }

    @Test
    void escapesHtmlAndRefusesScriptLinks() {
        String html = LegalDocs.inline("<script>x</script> [click](javascript:alert(1)) [ok](/legal/terms)");
        assertThat(html).doesNotContain("<script>").contains("&lt;script&gt;")
                .doesNotContain("href=\"javascript").contains("<a href=\"/legal/terms\">ok</a>");
    }

    @Test
    void bothDocumentsCarryTheCurrentVersion() {
        assertThat(LegalDocs.privacyMarkdown()).contains(LegalDocs.VERSION);
        assertThat(LegalDocs.termsMarkdown()).contains(LegalDocs.VERSION);
    }
}
