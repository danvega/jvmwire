package dev.jvmwire.mcp;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.jvmwire.domain.ArticleView;
import dev.jvmwire.domain.FeedHealth;
import dev.jvmwire.domain.StoryClusterView;
import dev.jvmwire.domain.Topic;
import dev.jvmwire.service.NewsService;
import dev.jvmwire.tracker.TrackerService;
import dev.jvmwire.tracker.TrackerService.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;

@Service
public class JvmWireMcpTools {

    private final NewsService newsService;

    private final TrackerService trackers;

    public JvmWireMcpTools(NewsService newsService, TrackerService trackers) {
        this.trackers = trackers;
        this.newsService = newsService;
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record NewsItem(
            long id,
            String title,
            String url,
            String source,
            String domain,
            String publishedAt,
            String relativeTime,
            String primaryTopic,
            List<String> topics,
            @Nullable String summary,
            @Nullable String releaseProject,
            @Nullable String releaseVersion,
            @Nullable Integer points,
            @Nullable String commentsUrl,
            @Nullable Long clusterId,
            int relatedCount
    ) {
        static NewsItem from(ArticleView v) {
            return new NewsItem(
                    v.id(),
                    v.title(),
                    v.url(),
                    v.sourceName(),
                    v.domain(),
                    v.publishedIso(),
                    v.relativeTime(),
                    v.primaryTopic().slug(),
                    v.topics(),
                    v.summary(),
                    v.releaseProject(),
                    v.releaseVersion(),
                    v.points(),
                    v.commentsUrl(),
                    v.clusterId(),
                    v.relatedCount()
            );
        }
    }

    public record LatestNewsResponse(int count, String latestCursor, List<NewsItem> items) {}

    public record SourceStatus(
            String slug,
            String name,
            String topic,
            String type,
            String status,
            long articleCount,
            String lastFetchedAt,
            String lastError
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ClusterResponse(boolean found, @Nullable Long clusterId, @Nullable NewsItem lead, List<NewsItem> related) {}

    @McpTool(
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false),
            generateOutputSchema = true,
            name = "get_latest_news",
            title = "Get latest Java, Spring, and AI news",
            description = "Returns the newest curated news items from JVM Wire. Supports optional topic filtering (java, spring, ai, release, mcp, security) and an ISO-8601 `since` cursor for incremental polling."
    )
    public LatestNewsResponse getLatestNews(
            @McpToolParam(required = false, description = "Topic filter: java, spring, ai, release, mcp, or security. Omit for all topics.") String topic,
            @McpToolParam(required = false, description = "Optional ISO-8601 timestamp or YYYY-MM-DD date. Only articles published after this time are returned.") String since,
            @McpToolParam(required = false, description = "Maximum articles to return (default 15, max 50).") Integer limit
    ) {
        Topic parsedTopic = Topic.fromParam(topic).orElse(null);
        Instant sinceInstant = parseInstant(since);
        int capped = limit == null ? 15 : Math.max(1, Math.min(limit, 50));
        List<ArticleView> views = newsService.getLatest(parsedTopic, sinceInstant, capped);
        String cursor = views.isEmpty() ? Instant.now().toString() : views.getFirst().publishedIso();
        return new LatestNewsResponse(views.size(), cursor, views.stream().map(NewsItem::from).toList());
    }

    @McpTool(
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false),
            name = "search_news",
            title = "Search JVM Wire news archive",
            description = "Full-text search across titles, summaries, release projects, and version numbers aggregated by JVM Wire."
    )
    public List<NewsItem> searchNews(
            @McpToolParam(required = true, description = "Search query, e.g. 'Spring AI MCP', 'virtual threads', 'LangChain4j', or 'Java 26'.") String query,
            @McpToolParam(required = false, description = "Optional topic filter: java, spring, ai, release, mcp, or security.") String topic,
            @McpToolParam(required = false, description = "Optional ISO-8601 timestamp or YYYY-MM-DD lower bound for publication date.") String fromDate,
            @McpToolParam(required = false, description = "Maximum results to return (default 15, max 50).") Integer limit
    ) {
        Topic parsedTopic = Topic.fromParam(topic).orElse(null);
        Instant fromInstant = parseInstant(fromDate);
        int capped = limit == null ? 15 : Math.max(1, Math.min(limit, 50));
        return newsService.search(query, parsedTopic, fromInstant, capped).stream()
                .map(NewsItem::from)
                .toList();
    }

    @McpTool(
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false),
            generateOutputSchema = true,
            name = "get_story_cluster",
            title = "Get grouped story cluster",
            description = "Fetches a lead story and all related coverage grouped into the same story cluster. Accepts either an article ID or a cluster ID."
    )
    public ClusterResponse getStoryCluster(
            @McpToolParam(required = true, description = "Article ID or cluster ID returned by get_latest_news or search_news.") long id,
            @McpToolParam(required = false, description = "Set true if `id` is a clusterId rather than an article id.") Boolean isClusterId
    ) {
        Optional<StoryClusterView> found = Boolean.TRUE.equals(isClusterId)
                ? newsService.getClusterById(id)
                : newsService.getStoryOrCluster(id);
        return found.map(cluster -> new ClusterResponse(
                        true,
                        cluster.clusterId() > 0 ? cluster.clusterId() : null,
                        NewsItem.from(cluster.lead()),
                        cluster.related().stream().map(NewsItem::from).toList()
                ))
                .orElse(new ClusterResponse(false, null, null, List.of()));
    }

    @McpTool(
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false),
            name = "get_release_radar",
            title = "Get framework and JDK releases",
            description = "Returns recent software releases tracked across Spring, Oracle JDK, Kotlin, Scala, Quarkus, Gradle, AI, MCP, and other JVM projects."
    )
    public List<NewsItem> getReleaseRadar(
            @McpToolParam(required = false, description = "Optional project name filter, e.g. 'Spring Boot', 'Spring AI', 'LangChain4j', or 'MCP'.") String project,
            @McpToolParam(required = false, description = "Optional ISO-8601 timestamp or YYYY-MM-DD lower bound.") String since,
            @McpToolParam(required = false, description = "Maximum releases to return (default 15, max 40).") Integer limit
    ) {
        Instant sinceInstant = parseInstant(since);
        int capped = limit == null ? 15 : Math.max(1, Math.min(limit, 40));
        return newsService.getReleases(project, sinceInstant, capped).stream()
                .map(NewsItem::from)
                .toList();
    }

    @McpTool(
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false),
            name = "list_sources",
            title = "List aggregated news sources and health",
            description = "Lists all feeds aggregated by JVM Wire along with live health status, article count, and last fetch timestamp."
    )
    public List<SourceStatus> listSources(
            @McpToolParam(required = false, description = "Optional primary topic filter: java, spring, ai, release, mcp.") String topic
    ) {
        Topic parsedTopic = Topic.fromParam(topic).orElse(null);
        List<FeedHealth> health = newsService.listFeedHealth();
        return health.stream()
                .filter(h -> parsedTopic == null || h.primaryTopic() == parsedTopic)
                .map(h -> new SourceStatus(
                        h.slug(),
                        h.name(),
                        h.primaryTopic().slug(),
                        h.sourceType().name(),
                        h.statusLabel(),
                        h.articleCount(),
                        h.lastFetchedAt() == null ? null : h.lastFetchedAt().toString(),
                        h.lastError()
                ))
                .toList();
    }

    private Instant parseInstant(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            return Instant.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDate.parse(trimmed).atStartOfDay(ZoneOffset.UTC).toInstant();
            } catch (DateTimeParseException ignored2) {
                return null;
            }
        }
    }

    @McpTool(name = "get_security_advisories", description = "Recent Maven and Java runtime advisories with affected ranges, published fixes and CISA KEV matches. Verify against the source.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public List<Advisory> getSecurityAdvisories(
            @McpToolParam(required = false, description = "Search terms.") String query,
            @McpToolParam(required = false, description = "Optional filter by severity, Maven, Runtime or Known exploited.") String filter,
            @McpToolParam(required = false, description = "Result count, default 15, maximum 40.") Integer limit) {
        return TrackerService.search(trackers.security(), query, filter).stream()
                .limit(limit == null ? 15 : Math.clamp(limit, 1, 40)).toList();
    }

    @McpTool(name = "get_jdk_releases", description = "Oracle JDK release notes and OpenJDK development tags.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public List<Jdk> getJdkReleases(
            @McpToolParam(required = false, description = "Search terms.") String query,
            @McpToolParam(required = false, description = "Optional filter by Oracle releases, LTS, Critical patch update or Early builds.") String filter,
            @McpToolParam(required = false, description = "Result count, default 15, maximum 40.") Integer limit) {
        return TrackerService.search(trackers.jdks(), query, filter).stream()
                .limit(limit == null ? 15 : Math.clamp(limit, 1, 40)).toList();
    }

    @McpTool(name = "search_jeps", description = "Find JDK Enhancement Proposals by number, title or JDK release and track status changes.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public List<Jep> searchJeps(
            @McpToolParam(required = false, description = "Search terms.") String query,
            @McpToolParam(required = false, description = "Optional filter by proposal status or Changed.") String filter,
            @McpToolParam(required = false, description = "Result count, default 15, maximum 40.") Integer limit) {
        return TrackerService.search(trackers.jeps(), query, filter).stream()
                .limit(limit == null ? 15 : Math.clamp(limit, 1, 40)).toList();
    }

    @McpTool(name = "find_java_champions", description = "Search the Java Champions directory by name, country or nomination year.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public List<Champion> findJavaChampions(
            @McpToolParam(required = false, description = "Search terms.") String query,
            @McpToolParam(required = false, description = "Optional filter by country or nomination year.") String filter,
            @McpToolParam(required = false, description = "Result count, default 15, maximum 40.") Integer limit) {
        return TrackerService.search(trackers.champions(), query, filter).stream()
                .limit(limit == null ? 15 : Math.clamp(limit, 1, 40)).toList();
    }

    @McpTool(name = "get_community_discussions", description = "Find JVM discussions on DEV and Hacker News with links to the original story and comments.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public List<Discussion> getCommunityDiscussions(
            @McpToolParam(required = false, description = "Search terms.") String query,
            @McpToolParam(required = false, description = "Optional filter by DEV or Hacker News.") String filter,
            @McpToolParam(required = false, description = "Result count, default 15, maximum 40.") Integer limit) {
        return TrackerService.search(trackers.discussions(), query, filter).stream()
                .limit(limit == null ? 15 : Math.clamp(limit, 1, 40)).toList();
    }
}
