package dev.jvmwire.ingest;

import dev.jvmwire.config.AppProperties;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class HackerNewsFetcher {

    private static final List<String> QUERIES = List.of(
            "Spring Boot",
            "Spring AI",
            "LangChain4j",
            "Model Context Protocol",
            "OpenJDK",
            "JVM",
            "Quarkus",
            "Java", "JDK", "JEP", "Kotlin", "GraalVM", "Gradle", "Maven", "Micronaut"
    );

    private static final Pattern RELEVANT = Pattern.compile(
            "\\b(java|jdk|openjdk|jvm|jep|spring|quarkus|micronaut|graalvm|langchain4j|kotlin|maven|gradle|mcp|model context protocol|hibernate|jakarta|intellij)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private final FeedFetcher feedFetcher;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;

    public HackerNewsFetcher(FeedFetcher feedFetcher, ObjectMapper objectMapper, AppProperties properties) {
        this.feedFetcher = feedFetcher;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public List<RssAtomParser.ParsedItem> fetchRecent() throws Exception {
        int minPoints = Math.max(5, properties.ingest().hnMinPoints());
        long sinceEpoch = Instant.now().minusSeconds(14 * 24 * 3600L).getEpochSecond();
        Map<String, RssAtomParser.ParsedItem> deduped = new LinkedHashMap<>();

        for (String query : QUERIES) {
            String encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8);
            String filters = URLEncoder.encode("points>=" + minPoints + ",created_at_i>" + sinceEpoch, StandardCharsets.UTF_8);
            String url = "https://hn.algolia.com/api/v1/search_by_date?tags=story&restrictSearchableAttributes=title&hitsPerPage=50&query="
                    + encodedQuery + "&numericFilters=" + filters;

            String json = feedFetcher.fetchJson(url);
            JsonNode root = objectMapper.readTree(json);
            JsonNode hits = root.path("hits");
            if (!hits.isArray()) {
                continue;
            }
            for (JsonNode hit : hits) {
                String objectId = hit.path("objectID").asText("");
                String title = TextSanitizer.cleanTitle(hit.path("title").asText(""));
                if (title.isBlank() || !RELEVANT.matcher(title).find()) {
                    continue;
                }
                String storyUrl = TextSanitizer.safeHttpUrl(hit.path("url").asText(null));
                String commentsUrl = objectId.isBlank() ? null : "https://news.ycombinator.com/item?id=" + objectId;
                if (storyUrl == null) {
                    storyUrl = commentsUrl;
                }
                if (storyUrl == null) {
                    continue;
                }
                int points = hit.path("points").asInt(0);
                int comments = hit.path("num_comments").asInt(0);
                String author = hit.path("author").asText(null);
                long createdEpoch = hit.path("created_at_i").asLong(Instant.now().getEpochSecond());
                Instant publishedAt = Instant.ofEpochSecond(createdEpoch);
                String summary = points + " points and " + comments + " comments on Hacker News.";

                deduped.putIfAbsent(objectId.isBlank() ? storyUrl : objectId, new RssAtomParser.ParsedItem(
                        "hn-" + objectId,
                        storyUrl,
                        title,
                        summary,
                        author,
                        null,
                        points,
                        commentsUrl,
                        publishedAt
                ));
            }
        }
        return new ArrayList<>(deduped.values());
    }
}
