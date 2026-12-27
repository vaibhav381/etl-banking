package com.example.banking.slam.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class OutboxEventRepository {

    private final JdbcTemplate jdbc;

    public OutboxEventRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void save(String id, String aggregateId, String eventType, String topic, String payload) {
        jdbc.update(
                """
                INSERT INTO outbox_event
                    (id, aggregate_id, event_type, topic, event_payload, status)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                id, aggregateId, eventType, topic, payload, "PENDING"
        );
    }

    /**
     * Must be called inside a transaction so row locks remain held until the
     * PROCESSING state and lease are committed together.
     */
    public List<OutboxMessage> claimBatch(int batchSize, long lockDurationSeconds) {
        List<OutboxMessage> messages = jdbc.query(
                """
                SELECT id, aggregate_id, topic, event_payload, attempts
                FROM outbox_event
                WHERE (status = 'PENDING' AND next_attempt_at <= CURRENT_TIMESTAMP)
                   OR (status = 'PROCESSING' AND locked_until <= CURRENT_TIMESTAMP)
                ORDER BY created_at
                LIMIT ?
                FOR UPDATE SKIP LOCKED
                """,
                (rs, rowNum) -> new OutboxMessage(
                        rs.getString("id"),
                        rs.getString("aggregate_id"),
                        rs.getString("topic"),
                        rs.getString("event_payload"),
                        rs.getInt("attempts") + 1
                ),
                batchSize
        );

        for (OutboxMessage message : messages) {
            jdbc.update(
                    """
                    UPDATE outbox_event
                    SET status = 'PROCESSING',
                        attempts = attempts + 1,
                        locked_until = DATE_ADD(CURRENT_TIMESTAMP, INTERVAL ? SECOND)
                    WHERE id = ?
                    """,
                    lockDurationSeconds,
                    message.id()
            );
        }
        return messages;
    }

    public void markPublished(String id) {
        jdbc.update(
                """
                UPDATE outbox_event
                SET status = 'PUBLISHED',
                    published_at = CURRENT_TIMESTAMP,
                    locked_until = NULL,
                    last_error = NULL
                WHERE id = ? AND status = 'PROCESSING'
                """,
                id
        );
    }

    public void scheduleRetry(String id, Timestamp nextAttempt, String error) {
        jdbc.update(
                """
                UPDATE outbox_event
                SET status = 'PENDING',
                    next_attempt_at = ?,
                    locked_until = NULL,
                    last_error = ?
                WHERE id = ? AND status = 'PROCESSING'
                """,
                nextAttempt, error, id
        );
    }

    public record OutboxMessage(
            String id,
            String aggregateId,
            String topic,
            String payload,
            int attempts
    ) {
    }
}
