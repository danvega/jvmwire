package dev.jvmwire;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jvmwire.domain.Source;
import dev.jvmwire.domain.SourceType;
import dev.jvmwire.domain.Topic;
import dev.jvmwire.ingest.ArticleClassifier;
import org.junit.jupiter.api.Test;

class ArticleClassifierTest {

    private final ArticleClassifier classifier = new ArticleClassifier();

    @Test
    void classifiesSpringAiReleaseWithProjectAndVersion() {
        Source source = new Source(
                1L, "spring-ai-releases", "Spring AI Releases",
                "https://github.com/spring-projects/spring-ai/releases.atom",
                "https://github.com/spring-projects/spring-ai/releases",
                SourceType.GITHUB_RELEASE, Topic.RELEASE, 28, 15, true,
                null, null, null, null, null, 0, null
        );
        var result = classifier.classify(source, "v2.0.3 — Spring AI MCP Server Improvements", "Added Streamable HTTP transport", null);
        assertThat(result.primaryTopic()).isEqualTo(Topic.RELEASE);
        assertThat(result.release()).isTrue();
        assertThat(result.releaseProject()).isEqualTo("Spring AI");
        assertThat(result.releaseVersion()).isEqualTo("2.0.3");
        assertThat(result.topics()).contains("spring", "ai", "mcp", "release");
        assertThat(result.importanceScore()).isGreaterThan(50.0);
    }

    @Test
    void preservesReleaseQualifiersAndJdkPatchNumbers() {
        Source source = new Source(3L, "netty-releases", "Netty Releases",
                "https://github.com/netty/netty/releases.atom", "https://netty.io",
                SourceType.GITHUB_RELEASE, Topic.RELEASE, 20, 30, true,
                null, null, null, null, null, 0, null);
        var netty = classifier.classify(source, "netty-4.2.22.Final", "", null);
        assertThat(netty.releaseProject()).isEqualTo("Netty");
        assertThat(netty.releaseVersion()).isEqualTo("4.2.22.Final");
        assertThat(classifier.classify(source, "v3.40.2.1", "", null).releaseVersion()).isEqualTo("3.40.2.1");
    }

    @Test
    void boostsSpringAndAiIntersectionStories() {
        Source source = new Source(
                2L, "spring-blog", "Spring Blog",
                "https://spring.io/blog.atom", "https://spring.io/blog",
                SourceType.RSS_ATOM, Topic.SPRING, 25, 10, true,
                null, null, null, null, null, 0, null
        );
        var aiStory = classifier.classify(source, "Building AI Agents with Spring AI and MCP", "Guide to agents", null);
        var regularStory = classifier.classify(source, "Spring Batch Maintenance Update", "Bug fixes", null);
        assertThat(aiStory.importanceScore()).isGreaterThan(regularStory.importanceScore());
    }
}
