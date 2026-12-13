package com.example.banking.slam.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class OutboxEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxEventPublisher.class);

    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transactionTemplate;
    private final int batchSize;
    private final long lockDurationSeconds;

    public OutboxEventPublisher(
            JdbcTemplate jdbc,
            KafkaTemplate<String, String> kafka,
            TransactionTemplate transactionTemplate,
            @Value("${app.outbox.batch-size:20}") int batchSize,
            @Value("${app.outbox.lock-duration-seconds:60}") long lockDurationSeconds
    ) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.transactionTemplate = transactionTemplate;
        this.batchSize = batchSize;
        this.lockDurationSeconds = lockDurationSeconds;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:1000}")
    public void publishPendingEvents() {
        List<OutboxMessage> messages = claimBatch();
        for (OutboxMessage message : messages) {
            publish(message);
        }
    }

    private List<OutboxMessage> claimBatch() {
        return transactionTemplate.execute(status -> {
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
        });
    }

    private void publish(OutboxMessage message) {
        try {
            kafka.send(message.topic(), message.aggregateId(), message.payload())
                    .get(10, TimeUnit.SECONDS);

            jdbc.update(
                    """
                    UPDATE outbox_event
                    SET status = 'PUBLISHED',
                        published_at = CURRENT_TIMESTAMP,
                        locked_until = NULL,
                        last_error = NULL
                    WHERE id = ? AND status = 'PROCESSING'
                    """,
                    message.id()
            );
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            recordFailure(message, exception);
        } catch (Exception exception) {
            recordFailure(message, exception);
        }
    }

    private void recordFailure(OutboxMessage message, Exception exception) {
        String error = exception.getMessage() == null
                ? exception.getClass().getSimpleName()
                : exception.getMessage();
        error = error.substring(0, Math.min(1000, error.length()));

        long retryDelaySeconds = Math.min(300, 1L << Math.min(message.attempts(), 8));
        Timestamp nextAttempt = Timestamp.from(Instant.now().plusSeconds(retryDelaySeconds));

        jdbc.update(
                """
                UPDATE outbox_event
                SET status = 'PENDING',
                    next_attempt_at = ?,
                    locked_until = NULL,
                    last_error = ?
                WHERE id = ?
                """,
                nextAttempt, error, message.id()
        );

        log.warn("Outbox event {} publish attempt {} failed; retry scheduled in {} seconds",
                message.id(), message.attempts(), retryDelaySeconds, exception);
    }

    private record OutboxMessage(
            String id,
            String aggregateId,
            String topic,
            String payload,
            int attempts
    ) {
    }
}
