package dev.jvmwire;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jvmwire.domain.Article;
import dev.jvmwire.domain.Topic;
import dev.jvmwire.ingest.StoryClusterer;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class StoryClustererTest {

    private final StoryClusterer clusterer = new StoryClusterer();

    @Test
    void clustersMatchingHeadlinesAcrossDifferentSources() {
        Article a1 = article(1L, 1L, "Spring Boot 4.1.3 Released with Virtual Thread Improvements", false);
        Article a2 = article(2L, 2L, "InfoQ: Spring Boot 4.1.3 with Virtual Thread Improvements", false);
        Article unrelated = article(3L, 3L, "OpenAI Announces New Reasoning Model Benchmark", false);

        assertThat(clusterer.findMatchingArticle(a2, List.of(a1, unrelated)))
                .isPresent()
                .get()
                .extracting(Article::id)
                .isEqualTo(1L);
    }

    @Test
    void doesNotClusterUnrelatedHeadlines() {
        Article a1 = article(1L, 1L, "Spring Boot 4.1.3 Virtual Thread Guide", false);
        Article a2 = article(2L, 2L, "LangChain4j Adds Gemini Embedding Support", false);

        assertThat(clusterer.findMatchingArticle(a2, List.of(a1))).isEmpty();
    }

    private Article article(long id, long sourceId, String title, boolean release) {
        return new Article(
                id, sourceId, "src-" + sourceId, "Source " + sourceId, "https://example.com",
                null, "ext-" + id, "https://example.com/" + id, "https://example.com/" + id,
                title, "", null, null, Topic.JAVA, List.of("java"),
                null, null, release, null, null, 20.0, Instant.now(), Instant.now()
        );
    }
}
