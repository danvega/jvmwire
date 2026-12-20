package dev.jvmwire;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jvmwire.ingest.TextSanitizer;
import org.junit.jupiter.api.Test;

class TextSanitizerTest {

    @Test
    void canonicalizesUrlsAndStripsTrackingParams() {
        String raw = "https://Spring.IO/blog/2026/12/spring-ai/?utm_source=hn&ref=feed&page=2#comments";
        assertThat(TextSanitizer.canonicalizeUrl(raw))
                .isEqualTo("https://spring.io/blog/2026/12/spring-ai?page=2");
    }

    @Test
    void rejectsJavascriptAndUnsafeSchemes() {
        assertThat(TextSanitizer.safeHttpUrl("javascript:alert(1)")).isNull();
        assertThat(TextSanitizer.safeHttpUrl("data:text/html,<script>alert(1)</script>")).isNull();
        assertThat(TextSanitizer.safeHttpUrl("https://inside.java/feed.xml")).isEqualTo("https://inside.java/feed.xml");
    }

    @Test
    void stripsHtmlAndClipsSummaryCleanly() {
        String html = "<p>⭐ Spring AI <strong>2.0.3</strong> introduces improved Streamable HTTP MCP transport and better advisor composition.</p>";
        String cleaned = TextSanitizer.cleanSummary(html, 70);
        assertThat(cleaned).doesNotContain("<", ">", "⭐").endsWith("...");
        assertThat(cleaned.length()).isLessThanOrEqualTo(73);
    }

    @Test
    void cleansEditorialTitlePrefixesAndDetectsBareVersions() {
        assertThat(TextSanitizer.cleanTitle("Article: Java News Roundup")).isEqualTo("Java News Roundup");
        assertThat(TextSanitizer.isBareVersionTitle("v4.2.1")).isTrue();
        assertThat(TextSanitizer.isBareVersionTitle("2.1.0-RC2")).isTrue();
        assertThat(TextSanitizer.isBareVersionTitle("Spring AI 2.1.1 Available Now")).isFalse();
    }
}
