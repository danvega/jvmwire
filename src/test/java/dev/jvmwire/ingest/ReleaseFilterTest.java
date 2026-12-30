package dev.jvmwire.ingest;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReleaseFilterTest {

    @Test
    void keepsJakartaAgenticAiPreReleases() {
        assertThat(IngestionService.keepRelease("jakarta-agentic-ai-releases", "Jakarta Agentic AI 1.0.0-M1")).isTrue();
        assertThat(IngestionService.keepRelease("jakarta-agentic-ai-releases", "Jakarta Agentic AI 1.0.0-RC1")).isTrue();
    }

    @Test
    void stillDropsPreReleasesFromOtherProjects() {
        assertThat(IngestionService.keepRelease("quarkus-releases", "4.1.0.CR1")).isFalse();
        assertThat(IngestionService.keepRelease("micronaut-core-releases", "Micronaut 5.3.0-M1")).isFalse();
        assertThat(IngestionService.keepRelease("quarkus-releases", "4.0.2")).isTrue();
    }
}
