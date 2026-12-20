package dev.jvmwire.domain;

import java.time.Instant;
import java.util.List;

public record Article(
        long id,
        long sourceId,
        String sourceSlug,
        String sourceName,
        String sourceSiteUrl,
        Long clusterId,
        String externalId,
        String canonicalUrl,
        String url,
        String title,
        String summary,
        String author,
        String imageUrl,
        Topic primaryTopic,
        List<String> topics,
        String releaseProject,
        String releaseVersion,
        boolean release,
        Integer points,
        String commentsUrl,
        double importanceScore,
        Instant publishedAt,
        Instant fetchedAt
) {}
