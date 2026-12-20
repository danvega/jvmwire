package dev.jvmwire.domain;

import java.time.Instant;

public record Source(
        long id,
        String slug,
        String name,
        String url,
        String siteUrl,
        SourceType sourceType,
        Topic primaryTopic,
        int trustWeight,
        int fetchIntervalMinutes,
        boolean enabled,
        String etag,
        String lastModified,
        Instant lastFetchedAt,
        Instant lastSuccessAt,
        String lastError,
        int consecutiveFailures,
        Integer lastLatencyMs
) {}
