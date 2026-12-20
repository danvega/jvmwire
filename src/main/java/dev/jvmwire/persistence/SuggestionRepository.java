package dev.jvmwire.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class SuggestionRepository {
    public record Suggestion(long id, String name, String siteUrl, String feedUrl) {}
    public enum Result { SAVED, DUPLICATE, FULL }

    private final JdbcClient jdbc;

    public SuggestionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public Result submit(String name, String site, String feed) {
        // Serialize submissions so concurrent requests respect the queue limits.
        jdbc.sql("LOCK TABLE source_suggestions IN SHARE ROW EXCLUSIVE MODE").update();
        boolean full = jdbc.sql("""
                SELECT count(*) >= 500 OR count(*) FILTER (WHERE submitted_at > now() - interval '1 hour') >= 30
                FROM source_suggestions
                """).query(Boolean.class).single();
        if (full) return Result.FULL;

        int inserted = jdbc.sql("""
                INSERT INTO source_suggestions (name, site_url, feed_url)
                SELECT :name, :site, :feed
                WHERE NOT EXISTS (
                    SELECT 1 FROM sources WHERE rtrim(site_url, '/') = rtrim(:site, '/')
                       OR url = :site OR url = :feed
                )
                ON CONFLICT DO NOTHING
                """).param("name", name).param("site", site).param("feed", feed).update();
        return inserted == 1 ? Result.SAVED : Result.DUPLICATE;
    }

    public List<Suggestion> pending() {
        return jdbc.sql("SELECT id, name, site_url, feed_url FROM source_suggestions ORDER BY id")
                .query(Suggestion.class).list();
    }

    public Optional<Suggestion> find(long id) {
        return jdbc.sql("SELECT id, name, site_url, feed_url FROM source_suggestions WHERE id = ?")
                .param(id).query(Suggestion.class).optional();
    }

    public void dismiss(long id) {
        jdbc.sql("DELETE FROM source_suggestions WHERE id = ?").param(id).update();
    }
}
