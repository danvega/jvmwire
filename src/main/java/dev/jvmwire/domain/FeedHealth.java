package dev.jvmwire.domain;

import java.time.Instant;

public record FeedHealth(
        long id,
        String slug,
        String name,
        String siteUrl,
        String feedUrl,
        SourceType sourceType,
        Topic primaryTopic,
        int trustWeight,
        int fetchIntervalMinutes,
        boolean enabled,
        Instant lastFetchedAt,
        Instant lastSuccessAt,
        String lastError,
        int consecutiveFailures,
        Integer lastLatencyMs,
        long articleCount,
        String statusLabel,
        String relativeLastFetch
) {}
