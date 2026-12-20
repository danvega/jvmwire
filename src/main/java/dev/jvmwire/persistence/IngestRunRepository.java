package dev.jvmwire.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class IngestRunRepository {

    private final JdbcClient jdbc;

    public IngestRunRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void record(
            long sourceId,
            Instant startedAt,
            Instant finishedAt,
            String status,
            Integer httpStatus,
            int itemsSeen,
            int itemsInserted,
            int latencyMs,
            String errorMessage
    ) {
        String clipped = errorMessage == null ? null : (errorMessage.length() > 500 ? errorMessage.substring(0, 500) : errorMessage);
        jdbc.sql("""
                INSERT INTO ingest_runs (
                    source_id, started_at, finished_at, status, http_status,
                    items_seen, items_inserted, latency_ms, error_message
                ) VALUES (
                    :sourceId, :startedAt, :finishedAt, :status, :httpStatus,
                    :itemsSeen, :itemsInserted, :latencyMs, :errorMessage
                )
                """)
                .param("sourceId", sourceId)
                .param("startedAt", Timestamp.from(startedAt))
                .param("finishedAt", Timestamp.from(finishedAt))
                .param("status", status)
                .param("httpStatus", httpStatus)
                .param("itemsSeen", itemsSeen)
                .param("itemsInserted", itemsInserted)
                .param("latencyMs", latencyMs)
                .param("errorMessage", clipped)
                .update();
    }
}
