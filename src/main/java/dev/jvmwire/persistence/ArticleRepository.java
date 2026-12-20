package dev.jvmwire.persistence;

import dev.jvmwire.domain.Article;
import dev.jvmwire.domain.Topic;
import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class ArticleRepository {

    private static final String ARTICLE_SELECT = """
            SELECT a.id, a.source_id, s.slug AS source_slug, s.name AS source_name, s.site_url AS source_site_url,
                   a.cluster_id, a.external_id, a.canonical_url, a.url, a.title, a.summary, a.author, a.image_url,
                   a.primary_topic, a.topics, a.release_project, a.release_version, a.is_release,
                   a.points, a.comments_url, a.importance_score, a.published_at, a.fetched_at
            FROM articles a
            JOIN sources s ON s.id = a.source_id
            """;

    // Keep the blog post in the wire and full-text search, but show the release
    // once in the version list when its upstream release is also available.
    private static final String PREFER_UPSTREAM = """
             AND (s.source_type = 'GITHUB_RELEASE' OR NOT EXISTS (
                SELECT 1 FROM articles other JOIN sources upstream ON upstream.id = other.source_id
                WHERE upstream.source_type = 'GITHUB_RELEASE' AND other.is_release
                  AND other.release_project = a.release_project AND other.release_version = a.release_version
                  AND other.published_at BETWEEN a.published_at - INTERVAL '7 days' AND a.published_at + INTERVAL '7 days'
             ))
            """;

    private final JdbcClient jdbc;
    private final JdbcTemplate jdbcTemplate;

    public ArticleRepository(JdbcClient jdbc, JdbcTemplate jdbcTemplate) {
        this.jdbc = jdbc;
        this.jdbcTemplate = jdbcTemplate;
    }

    public record NewArticleRecord(
            long sourceId,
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
            Instant publishedAt
    ) {}

    public void attachDiscussion(String canonical, String comments, int points) {
        jdbc.sql("""
                UPDATE articles SET comments_url = :comments, points = :points
                WHERE canonical_url = :url AND (comments_url IS NULL OR comments_url = :comments OR points < :points)
                """).param("url", canonical).param("comments", comments).param("points", points).update();
    }

    public Optional<Article> insertIfNew(NewArticleRecord record) {
        Long id = jdbcTemplate.execute(conn -> {
            String sql = """
                    INSERT INTO articles (
                        source_id, cluster_id, external_id, canonical_url, url, title, summary, author, image_url,
                        primary_topic, topics, release_project, release_version, is_release,
                        points, comments_url, importance_score, published_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (canonical_url) DO NOTHING
                    RETURNING id
                    """;
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setLong(1, record.sourceId());
            if (record.clusterId() != null) {
                ps.setLong(2, record.clusterId());
            } else {
                ps.setNull(2, Types.BIGINT);
            }
            ps.setString(3, record.externalId());
            ps.setString(4, record.canonicalUrl());
            ps.setString(5, record.url());
            ps.setString(6, record.title());
            ps.setString(7, record.summary() == null ? "" : record.summary());
            ps.setString(8, record.author());
            ps.setString(9, record.imageUrl());
            ps.setString(10, record.primaryTopic().name());
            Array topicsArray = conn.createArrayOf("text", record.topics().toArray(String[]::new));
            ps.setArray(11, topicsArray);
            ps.setString(12, record.releaseProject());
            ps.setString(13, record.releaseVersion());
            ps.setBoolean(14, record.release());
            if (record.points() != null) {
                ps.setInt(15, record.points());
            } else {
                ps.setNull(15, Types.INTEGER);
            }
            ps.setString(16, record.commentsUrl());
            ps.setDouble(17, record.importanceScore());
            ps.setTimestamp(18, Timestamp.from(record.publishedAt()));
            return ps;
        }, (PreparedStatement ps) -> {
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        });

        if (id == null) {
            return Optional.empty();
        }
        return findById(id);
    }

    public Optional<Article> findById(long id) {
        return jdbc.sql(ARTICLE_SELECT + " WHERE a.id = :id")
                .param("id", id)
                .query(this::mapArticle)
                .optional();
    }

    public List<Article> findLatest(Topic topic, Instant since, int limit) {
        StringBuilder sql = new StringBuilder(ARTICLE_SELECT).append(" WHERE 1=1");
        Map<String, Object> params = new HashMap<>();
        if (topic != null) {
            if (topic == Topic.RELEASE) {
                sql.append(" AND a.is_release = TRUE");
                if (since == null) sql.append(PREFER_UPSTREAM);
            } else {
                sql.append(" AND (a.primary_topic = :topic OR :topicLower = ANY(a.topics))");
                params.put("topic", topic.name());
                params.put("topicLower", topic.slug());
            }
        }
        if (since != null) {
            sql.append(" AND a.published_at > :since");
            params.put("since", Timestamp.from(since));
        }
        sql.append(" ORDER BY a.published_at DESC, a.id DESC LIMIT :limit");
        params.put("limit", clampLimit(limit, 30, 100));

        var stmt = jdbc.sql(sql.toString());
        params.forEach(stmt::param);
        return stmt.query(this::mapArticle).list();
    }

    public List<Article> findTopStories(Instant since, int limit) {
        return jdbc.sql(ARTICLE_SELECT + """
                WHERE a.published_at >= :since
                ORDER BY (a.importance_score + CASE WHEN a.is_release THEN 12 ELSE 0 END) DESC, a.published_at DESC
                LIMIT :limit
                """)
                .param("since", Timestamp.from(since))
                .param("limit", clampLimit(limit, 20, 60))
                .query(this::mapArticle)
                .list();
    }

    public List<Article> findReleases(String projectFilter, Instant since, int limit) {
        StringBuilder sql = new StringBuilder(ARTICLE_SELECT).append(" WHERE a.is_release = TRUE");
        if (since == null) sql.append(PREFER_UPSTREAM);
        Map<String, Object> params = new HashMap<>();
        if (projectFilter != null && !projectFilter.isBlank()) {
            sql.append(" AND (LOWER(COALESCE(a.release_project, '')) LIKE :proj OR LOWER(a.title) LIKE :proj)");
            params.put("proj", "%" + projectFilter.trim().toLowerCase() + "%");
        }
        if (since != null) {
            sql.append(" AND a.published_at > :since");
            params.put("since", Timestamp.from(since));
        }
        sql.append(" ORDER BY a.published_at DESC, a.id DESC LIMIT :limit");
        params.put("limit", clampLimit(limit, 20, 60));

        var stmt = jdbc.sql(sql.toString());
        params.forEach(stmt::param);
        return stmt.query(this::mapArticle).list();
    }

    public List<Article> search(String query, Topic topic, Instant fromDate, int limit) {
        if (query == null || query.isBlank()) {
            return findLatest(topic, fromDate, limit);
        }
        StringBuilder sql = new StringBuilder(ARTICLE_SELECT)
                .append(" WHERE a.search_vector @@ websearch_to_tsquery('english', :q)");
        Map<String, Object> params = new HashMap<>();
        params.put("q", query.trim());
        if (topic != null) {
            if (topic == Topic.RELEASE) {
                sql.append(" AND a.is_release = TRUE");
            } else {
                sql.append(" AND (a.primary_topic = :topic OR :topicLower = ANY(a.topics))");
                params.put("topic", topic.name());
                params.put("topicLower", topic.slug());
            }
        }
        if (fromDate != null) {
            sql.append(" AND a.published_at >= :fromDate");
            params.put("fromDate", Timestamp.from(fromDate));
        }
        sql.append(" ORDER BY ts_rank_cd(a.search_vector, websearch_to_tsquery('english', :q)) DESC, a.published_at DESC LIMIT :limit");
        params.put("limit", clampLimit(limit, 25, 100));

        var stmt = jdbc.sql(sql.toString());
        params.forEach(stmt::param);
        return stmt.query(this::mapArticle).list();
    }

    public List<Article> findRecentCandidatesForClustering(Instant since, int limit) {
        return jdbc.sql(ARTICLE_SELECT + """
                WHERE a.published_at >= :since
                ORDER BY a.published_at DESC
                LIMIT :limit
                """)
                .param("since", Timestamp.from(since))
                .param("limit", clampLimit(limit, 120, 300))
                .query(this::mapArticle)
                .list();
    }

    public List<Article> findByClusterId(long clusterId) {
        return jdbc.sql(ARTICLE_SELECT + """
                WHERE a.cluster_id = :clusterId
                ORDER BY a.importance_score DESC, a.published_at DESC
                """)
                .param("clusterId", clusterId)
                .query(this::mapArticle)
                .list();
    }

    public Map<Long, Integer> countByClusterIds(List<Long> clusterIds) {
        if (clusterIds == null || clusterIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Integer> counts = new HashMap<>();
        jdbc.sql("""
                SELECT cluster_id, COUNT(*) AS cnt
                FROM articles
                WHERE cluster_id IN (:ids)
                GROUP BY cluster_id
                """)
                .param("ids", clusterIds)
                .query(rs -> {
                    counts.put(rs.getLong("cluster_id"), rs.getInt("cnt"));
                });
        return counts;
    }

    public long createCluster(String title, Topic primaryTopic, double importance, Instant publishedAt) {
        GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO story_clusters (title, primary_topic, article_count, importance_score, first_published_at, last_published_at)
                VALUES (:title, :topic, 2, :importance, :pub, :pub)
                """)
                .param("title", title)
                .param("topic", primaryTopic.name())
                .param("importance", importance)
                .param("pub", Timestamp.from(publishedAt))
                .update(keyHolder, "id");
        Number key = keyHolder.getKey();
        return key == null ? -1L : key.longValue();
    }

    public void assignToCluster(long articleId, long clusterId) {
        jdbc.sql("UPDATE articles SET cluster_id = :clusterId WHERE id = :id")
                .param("clusterId", clusterId)
                .param("id", articleId)
                .update();
    }

    public void refreshClusterStats(long clusterId) {
        jdbc.sql("""
                UPDATE story_clusters sc
                SET article_count = stats.cnt,
                    importance_score = stats.max_score + (stats.cnt * 4.0),
                    first_published_at = stats.first_pub,
                    last_published_at = stats.last_pub
                FROM (
                    SELECT COUNT(*) AS cnt,
                           MAX(importance_score) AS max_score,
                           MIN(published_at) AS first_pub,
                           MAX(published_at) AS last_pub
                    FROM articles
                    WHERE cluster_id = :clusterId
                ) stats
                WHERE sc.id = :clusterId
                """)
                .param("clusterId", clusterId)
                .update();
    }

    public record SitemapStory(long id, Instant lastModified) {}

    /**
     * One entry per story page, using the same lead article that the story page
     * names as its canonical URL. A cluster's last change is its newest member.
     */
    public List<SitemapStory> findSitemapStories(Instant since, int limit) {
        return jdbc.sql("""
                SELECT id, last_published_at FROM (
                    SELECT a.id,
                           ROW_NUMBER() OVER (PARTITION BY COALESCE(a.cluster_id, -a.id)
                                              ORDER BY a.importance_score DESC, a.published_at DESC) AS rank,
                           MAX(a.published_at) OVER (PARTITION BY COALESCE(a.cluster_id, -a.id)) AS last_published_at
                    FROM articles a
                ) stories
                WHERE rank = 1 AND last_published_at >= :since
                ORDER BY last_published_at DESC, id DESC
                LIMIT :limit
                """)
                .param("since", Timestamp.from(since))
                .param("limit", limit)
                .query((rs, n) -> new SitemapStory(rs.getLong("id"), rs.getTimestamp("last_published_at").toInstant()))
                .list();
    }

    public long totalCount() {
        Long count = jdbc.sql("SELECT COUNT(*) FROM articles").query(Long.class).single();
        return count == null ? 0L : count;
    }

    public long countSince(Instant since) {
        Long count = jdbc.sql("SELECT COUNT(*) FROM articles WHERE published_at >= :since")
                .param("since", Timestamp.from(since))
                .query(Long.class)
                .single();
        return count == null ? 0L : count;
    }

    public boolean existsByCanonicalUrl(String canonicalUrl) {
        Integer found = jdbc.sql("SELECT 1 FROM articles WHERE canonical_url = :url LIMIT 1")
                .param("url", canonicalUrl)
                .query(Integer.class)
                .optional()
                .orElse(null);
        return found != null;
    }

    private Article mapArticle(ResultSet rs, int rowNum) throws SQLException {
        Array topicsArr = rs.getArray("topics");
        List<String> topics = List.of();
        if (topicsArr != null) {
            String[] raw = (String[]) topicsArr.getArray();
            if (raw != null) {
                topics = Arrays.asList(raw);
            }
        }
        return new Article(
                rs.getLong("id"),
                rs.getLong("source_id"),
                rs.getString("source_slug"),
                rs.getString("source_name"),
                rs.getString("source_site_url"),
                (Long) rs.getObject("cluster_id"),
                rs.getString("external_id"),
                rs.getString("canonical_url"),
                rs.getString("url"),
                rs.getString("title"),
                rs.getString("summary"),
                rs.getString("author"),
                rs.getString("image_url"),
                Topic.parseOrDefault(rs.getString("primary_topic"), Topic.JAVA),
                topics,
                rs.getString("release_project"),
                rs.getString("release_version"),
                rs.getBoolean("is_release"),
                (Integer) rs.getObject("points"),
                rs.getString("comments_url"),
                rs.getDouble("importance_score"),
                rs.getTimestamp("published_at").toInstant(),
                rs.getTimestamp("fetched_at").toInstant()
        );
    }

    private int clampLimit(int value, int fallback, int max) {
        if (value <= 0) {
            return fallback;
        }
        return Math.min(value, max);
    }
}
