package dev.jvmwire.persistence;

import dev.jvmwire.domain.Source;
import dev.jvmwire.domain.SourceSettings;
import dev.jvmwire.domain.SourceType;
import dev.jvmwire.domain.Topic;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class SourceRepository {

    private final JdbcClient jdbc;

    public SourceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Source> findAllEnabled() {
        return jdbc.sql("""
                SELECT id, slug, name, url, site_url, source_type, primary_topic, trust_weight,
                       fetch_interval_minutes, enabled, etag, last_modified, last_fetched_at,
                       last_success_at, last_error, consecutive_failures, last_latency_ms
                FROM sources
                WHERE enabled = TRUE
                ORDER BY trust_weight DESC, name ASC
                """)
                .query(this::mapSource)
                .list();
    }

    public List<Source> findAll() {
        return jdbc.sql("""
                SELECT id, slug, name, url, site_url, source_type, primary_topic, trust_weight,
                       fetch_interval_minutes, enabled, etag, last_modified, last_fetched_at,
                       last_success_at, last_error, consecutive_failures, last_latency_ms
                FROM sources
                ORDER BY trust_weight DESC, name ASC
                """)
                .query(this::mapSource)
                .list();
    }

    public Optional<Source> findBySlug(String slug) {
        return jdbc.sql("""
                SELECT id, slug, name, url, site_url, source_type, primary_topic, trust_weight,
                       fetch_interval_minutes, enabled, etag, last_modified, last_fetched_at,
                       last_success_at, last_error, consecutive_failures, last_latency_ms
                FROM sources
                WHERE slug = :slug
                """)
                .param("slug", slug)
                .query(this::mapSource)
                .optional();
    }

    @Transactional
    public String save(String slug, SourceSettings settings) {
        // Serialize infrequent admin saves so concurrent requests cannot add the same feed.
        jdbc.sql("LOCK TABLE sources IN SHARE ROW EXCLUSIVE MODE").update();
        boolean duplicate = jdbc.sql("SELECT EXISTS(SELECT 1 FROM sources WHERE url = ? AND slug <> ?)")
                .params(settings.url(), slug == null ? "" : slug).query(Boolean.class).single();
        if (duplicate) {
            throw new IllegalArgumentException("Another source already uses this feed URL.");
        }

        boolean creating = slug == null;
        if (creating) {
            String base = settings.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")
                    .replaceAll("^-|-$", "");
            if (base.isEmpty()) base = "feed";
            base = base.substring(0, Math.min(90, base.length()));
            slug = base;
            for (int n = 2; findBySlug(slug).isPresent(); n++) {
                slug = base + "-" + n;
            }
        }

        // A replacement feed must not inherit the old endpoint's cache validators or backoff.
        String sql = creating ? """
                INSERT INTO sources (slug, name, url, site_url, source_type, primary_topic,
                                     trust_weight, fetch_interval_minutes, enabled)
                VALUES (:slug, :name, :url, :site, :type, :topic, :weight, :minutes, :enabled)
                """ : """
                UPDATE sources SET name=:name, url=:url, site_url=:site, source_type=:type,
                    primary_topic=:topic, trust_weight=:weight, fetch_interval_minutes=:minutes,
                    enabled=:enabled,
                    etag=CASE WHEN url=:url THEN etag END,
                    last_modified=CASE WHEN url=:url THEN last_modified END,
                    last_success_at=CASE WHEN url=:url THEN last_success_at END,
                    last_latency_ms=CASE WHEN url=:url THEN last_latency_ms END,
                    last_error=CASE WHEN url=:url THEN last_error END,
                    consecutive_failures=CASE WHEN url=:url THEN consecutive_failures ELSE 0 END,
                    last_fetched_at=CASE WHEN url=:url AND (enabled OR NOT :enabled) THEN last_fetched_at END
                WHERE slug=:slug
                """;
        jdbc.sql(sql).param("slug", slug).param("name", settings.name()).param("url", settings.url())
                .param("site", settings.siteUrl()).param("type", settings.sourceType().name())
                .param("topic", settings.primaryTopic().name()).param("weight", settings.trustWeight())
                .param("minutes", settings.fetchIntervalMinutes()).param("enabled", settings.enabled())
                .update();
        return slug;
    }

    public boolean setEnabled(String slug, boolean enabled) {
        return jdbc.sql("""
                UPDATE sources SET enabled=:enabled,
                    last_fetched_at=CASE WHEN :enabled AND NOT enabled THEN NULL ELSE last_fetched_at END
                WHERE slug=:slug
                """).param("slug", slug).param("enabled", enabled).update() == 1;
    }

    public List<SourceArticleCount> countArticlesBySource() {
        return jdbc.sql("""
                SELECT s.id AS source_id, COALESCE(t.item_count, a.cnt, 0) AS cnt
                FROM sources s
                LEFT JOIN (SELECT source_id, COUNT(*) AS cnt FROM articles GROUP BY source_id) a ON a.source_id=s.id
                LEFT JOIN tracker_snapshots t ON t.slug=s.slug
                """)
                .query((rs, rowNum) -> new SourceArticleCount(rs.getLong("source_id"), rs.getLong("cnt")))
                .list();
    }

    // Ignore stale poll results when an administrator has replaced the URL in flight.
    public void recordSuccess(Source source, String etag, String lastModified, int latencyMs) {
        jdbc.sql("""
                UPDATE sources
                SET last_fetched_at = NOW(),
                    last_success_at = NOW(),
                    last_error = NULL,
                    consecutive_failures = 0,
                    last_latency_ms = :latencyMs,
                    etag = COALESCE(:etag, etag),
                    last_modified = COALESCE(:lastModified, last_modified)
                WHERE id = :id AND url = :url
                """)
                .param("id", source.id())
                .param("url", source.url())
                .param("latencyMs", latencyMs)
                .param("etag", etag)
                .param("lastModified", lastModified)
                .update();
    }

    public void recordNotModified(Source source, int latencyMs) {
        jdbc.sql("""
                UPDATE sources
                SET last_fetched_at = NOW(),
                    last_success_at = NOW(),
                    last_error = NULL,
                    consecutive_failures = 0,
                    last_latency_ms = :latencyMs
                WHERE id = :id AND url = :url
                """)
                .param("id", source.id())
                .param("url", source.url())
                .param("latencyMs", latencyMs)
                .update();
    }

    public void recordFailure(Source source, String error, int latencyMs) {
        String clipped = error == null ? "Unknown error" : (error.length() > 500 ? error.substring(0, 500) : error);
        jdbc.sql("""
                UPDATE sources
                SET last_fetched_at = NOW(),
                    last_error = :error,
                    consecutive_failures = consecutive_failures + 1,
                    last_latency_ms = :latencyMs
                WHERE id = :id AND url = :url
                """)
                .param("id", source.id())
                .param("url", source.url())
                .param("error", clipped)
                .param("latencyMs", latencyMs)
                .update();
    }

    private Source mapSource(ResultSet rs, int rowNum) throws SQLException {
        return new Source(
                rs.getLong("id"),
                rs.getString("slug"),
                rs.getString("name"),
                rs.getString("url"),
                rs.getString("site_url"),
                SourceType.valueOf(rs.getString("source_type")),
                Topic.parseOrDefault(rs.getString("primary_topic"), Topic.JAVA),
                rs.getInt("trust_weight"),
                rs.getInt("fetch_interval_minutes"),
                rs.getBoolean("enabled"),
                rs.getString("etag"),
                rs.getString("last_modified"),
                toInstant(rs.getTimestamp("last_fetched_at")),
                toInstant(rs.getTimestamp("last_success_at")),
                rs.getString("last_error"),
                rs.getInt("consecutive_failures"),
                (Integer) rs.getObject("last_latency_ms")
        );
    }

    private Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }

    public record SourceArticleCount(long sourceId, long count) {}
}
