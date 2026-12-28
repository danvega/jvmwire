package dev.jvmwire.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jvmwire.domain.Article;
import dev.jvmwire.domain.ArticleView;
import dev.jvmwire.domain.Source;
import dev.jvmwire.domain.SourceType;
import dev.jvmwire.domain.Topic;
import dev.jvmwire.persistence.ArticleRepository;
import dev.jvmwire.persistence.SourceRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class FrontPageTest {

    private final ArticleRepository articles = mock(ArticleRepository.class);
    private final SourceRepository sources = mock(SourceRepository.class);
    private final NewsService news = new NewsService(articles, sources);

    @Test
    void showsOneReleasePerProjectInTheTopCards() {
        topStories(
                release(1, "micronaut-blog", "Micronaut Blog", "Micronaut", "4.10.28"),
                release(2, "micronaut-blog", "Micronaut Blog", "Micronaut", "5.2.11"),
                release(3, "quarkus-blog", "Quarkus Blog", "Quarkus", "4.0.2"),
                release(4, "quarkus-blog", "Quarkus Blog", "Quarkus", "3.27.6"),
                story(5, null, Topic.JAVA),
                story(6, null, Topic.JAVA),
                story(7, null, Topic.JAVA));

        NewsService.FrontPage page = news.loadFrontPage();

        assertThat(page.lead().lead().id()).isEqualTo(1);
        assertThat(ids(page.secondaryLeads())).containsExactly(3L, 5L, 6L, 7L);
    }

    @Test
    void aReleaseHeldBackFromTheTopCardsCanStillAppearInItsColumn() {
        Article older = release(1, "micronaut-blog", "Micronaut Blog", "Micronaut", "4.10.28");
        Article newer = release(2, "micronaut-blog", "Micronaut Blog", "Micronaut", "5.2.11");
        topStories(older, newer);
        latest(Topic.JAVA, older, newer);

        assertThat(ids(news.loadFrontPage().javaStories())).containsExactly(2L);
    }

    @Test
    void keepsReleasesWhoseProjectIsOnlyTheBlogName() {
        topStories(
                release(1, "foojay", "Foojay.io", "Foojay.io", "2.2.0"),
                release(2, "foojay", "Foojay.io", "Foojay.io", "8.1.0"));

        assertThat(ids(news.loadFrontPage().secondaryLeads())).containsExactly(2L);
    }

    @Test
    void limitsReleaseFeedsNamedAfterTheirProject() {
        when(sources.findAll()).thenReturn(List.of(new Source(
                1, "tachyon-mcp", "Tachyon MCP", "https://example.com/feed", "https://example.com",
                SourceType.GITHUB_RELEASE, Topic.MCP, 10, 30, true, null, null, null, null, null, 0, null)));
        topStories(
                release(1, "tachyon-mcp", "Tachyon MCP", "Tachyon MCP", "1.1.1"),
                release(2, "tachyon-mcp", "Tachyon MCP", "Tachyon MCP", "1.1.0"));

        assertThat(news.loadFrontPage().secondaryLeads()).isEmpty();
    }

    @Test
    void columnsSkipOtherCoverageOfAStoryAlreadyShown() {
        Article lead = story(1, null, Topic.JAVA);
        Article second = story(2, 90L, Topic.SPRING);
        topStories(lead, second);
        latest(Topic.SPRING, story(3, 90L, Topic.SPRING), story(4, 91L, Topic.SPRING));
        latest(Topic.JAVA, story(5, 91L, Topic.JAVA), story(6, null, Topic.JAVA), story(7, null, Topic.JAVA));

        NewsService.FrontPage page = news.loadFrontPage();

        assertThat(ids(page.springStories())).containsExactly(4L);
        assertThat(ids(page.javaStories())).containsExactly(6L, 7L);
    }

    private void topStories(Article... stories) {
        when(articles.findTopStories(any(), anyInt())).thenReturn(List.of(stories));
    }

    private void latest(Topic topic, Article... stories) {
        when(articles.findLatest(eq(topic), isNull(), anyInt())).thenReturn(List.of(stories));
    }

    private static List<Long> ids(List<ArticleView> views) {
        return views.stream().map(ArticleView::id).toList();
    }

    private static Article story(long id, Long clusterId, Topic topic) {
        return article(id, "blog-" + id, "Blog " + id, clusterId, topic, null, null);
    }

    private static Article release(long id, String slug, String source, String project, String version) {
        return article(id, slug, source, null, Topic.JAVA, project, version);
    }

    private static Article article(
            long id, String slug, String source, Long clusterId, Topic topic, String project, String version) {
        String url = "https://example.com/" + id;
        return new Article(
                id, 1, slug, source, "https://example.com", clusterId, "ext-" + id, url, url,
                "Story " + id, "", null, null, topic, List.of(topic.slug()),
                project, version, project != null, null, null, 20.0, Instant.now(), Instant.now());
    }
}
