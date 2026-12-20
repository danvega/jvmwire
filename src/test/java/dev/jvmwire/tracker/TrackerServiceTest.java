package dev.jvmwire.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jvmwire.tracker.TrackerService.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TrackerServiceTest {
    private final JsonMapper json = new JsonMapper();

    @Test
    void keepsMavenBranchesAndKnownExploitationWhenRuntimeReportsSameCve() {
        var github = TrackerService.maven(json.readTree("""
                [{"cve_id":"CVE-2026-0011","ghsa_id":"GHSA-test","severity":"high","summary":"Test",
                  "published_at":"2026-01-01T01:00:00Z","html_url":"https://github.com/advisories/GHSA-test",
                  "vulnerabilities":[{"package":{"ecosystem":"maven","name":"com.example:core"},
                    "vulnerable_version_range":"< 1.0","first_patched_version":"1.0"},
                    {"package":{"ecosystem":"maven","name":"com.example:core"},"vulnerable_version_range":"> 2.0"},
                    {"package":{"ecosystem":"npm","name":"unrelated"}}]},
                 {"withdrawn_at":"2026-01-02","vulnerabilities":[{"package":{"ecosystem":"maven","name":"withdrawn"}}]}]
                """));
        var runtime = TrackerService.runtime(json.readTree("""
                {"vulnerabilities":[{"cve":{"id":"CVE-2026-0011","published":"2026-01-02","metrics":{
                  "cvssMetricV31":[{"cvssData":{"baseSeverity":"HIGH"}}]}}},
                  {"cve":{"vulnStatus":"Rejected","id":"CVE-2026-0012"}}]}
                """));
        assertThat(runtime).extracting(Advisory::severity).containsExactly("high");
        assertThat(github).hasSize(1);
        var rows = TrackerService.merge(List.of(github.getFirst(),runtime.getFirst()), Set.of("CVE-2026-0011"));
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().exploited()).isTrue();
        assertThat(rows.getFirst().packages()).extracting(PackageFix::fixed).containsExactly("1.0", "");
        assertThat(TrackerService.search(rows, "example:core", "Known exploited")).hasSize(1);
        assertThat(TrackerService.search(rows, "example:core", "critical")).isEmpty();
    }

    @Test
    void filtersDevForRelevanceAndEngagementAndLinksOriginal() {
        var service = new TrackerService(null, json, null);
        var rows = service.devArticles("""
                [{"title":"Java","positive_reactions_count":1},{"title":"Design","positive_reactions_count":90,"url":"https://dev.to/x"},
                 {"title":"Scala","url":"https://other.org","comments_count":5},
                 {"id":5,"title":"Kotlin coroutines","url":"https://dev.to/u/coroutines","comments_count":2,
                  "canonical_url":"https://example.org/post","published_at":"2025-01-01T00:00:00Z"}]
                """.getBytes(StandardCharsets.UTF_8));
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().url()).isEqualTo("https://example.org/post");
        assertThat(rows.getFirst().commentsUrl()).isEqualTo("https://dev.to/u/coroutines#comments");
    }

    @Test
    void matchesNamesAcrossAccentsAndRejectsIncompleteDirectories() {
        var members = List.of(new Champion("Test Muñoz", "2024", "Spain", "", "", ""));
        assertThat(TrackerService.search(members, "munoz test", "2024")).isEqualTo(members);
        assertThat(TrackerService.search(members, "", "2023")).isEmpty();
        assertThatThrownBy(() -> TrackerService.members("members: []".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TrackerService.proposals(new byte[0], List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void oracleKeepsLtsReleaseNotesAndSkipsPerformanceBuilds() {
        var releases = TrackerService.oracle(json.readTree("""
                {"items":[{"jdkDetails":{"jdkVersion":"25","isLts":true},"releaseVersion":"25.0.5.1",
                  "releaseDate":"2026-11-17","releaseType":"CPU","releaseNotesUrl":"https://oracle.com/notes"},
                  {"releaseVersion":"25-perf","releaseNotesUrl":"https://oracle.com/special"}]}
                """));
        assertThat(releases).hasSize(1);
        assertThat(TrackerService.search(releases, "JDK 25", "LTS").getFirst().version()).isEqualTo("25.0.5.1");
    }
}
