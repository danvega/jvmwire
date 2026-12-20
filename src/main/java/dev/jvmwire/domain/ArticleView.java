package dev.jvmwire.domain;

import java.time.Instant;
import java.util.List;

public record ArticleView(
        long id,
        String sourceSlug,
        String sourceName,
        String domain,
        Long clusterId,
        int relatedCount,
        String url,
        String title,
        String summary,
        String author,
        Topic primaryTopic,
        List<String> topics,
        String releaseProject,
        String releaseVersion,
        boolean release,
        Integer points,
        String commentsUrl,
        double importanceScore,
        Instant publishedAt,
        String publishedIso,
        String relativeTime,
        String editorialDate
) {
    public String discussionLabel() {
        return commentsUrl != null && commentsUrl.startsWith("https://dev.to/") ? "DEV discussion" : "HN discussion";
    }
}
