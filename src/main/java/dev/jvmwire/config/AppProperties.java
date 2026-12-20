package dev.jvmwire.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jvmwire")
public record AppProperties(
        String siteUrl,
        Ingest ingest,
        Live live
) {
    public record Ingest(
            boolean enabled,
            Duration initialDelay,
            Duration interval,
            Duration requestTimeout,
            int maxItemsPerFeed,
            String userAgent,
            int maxConcurrency,
            int hnMinPoints
    ) {}

    public record Live(
            Duration heartbeatInterval,
            int replayBufferSize
    ) {}
}
