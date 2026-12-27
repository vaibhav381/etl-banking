package com.example.banking.slam.messaging;

import com.example.banking.slam.repository.OutboxEventRepository;
import com.example.banking.slam.repository.OutboxEventRepository.OutboxMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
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

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transactionTemplate;
    private final int batchSize;
    private final long lockDurationSeconds;

    public OutboxEventPublisher(
            OutboxEventRepository outboxEventRepository,
            KafkaTemplate<String, String> kafka,
            TransactionTemplate transactionTemplate,
            @Value("${app.outbox.batch-size:20}") int batchSize,
            @Value("${app.outbox.lock-duration-seconds:300}") long lockDurationSeconds
    ) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafka = kafka;
        this.transactionTemplate = transactionTemplate;
        this.batchSize = batchSize;
        this.lockDurationSeconds = lockDurationSeconds;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:1000}")
    public void publishPendingEvents() {
        List<OutboxMessage> messages = transactionTemplate.execute(
                status -> outboxEventRepository.claimBatch(batchSize, lockDurationSeconds)
        );

        if (messages == null || messages.isEmpty()) {
            return;
        }

        for (OutboxMessage message : messages) {
            publish(message);
        }
    }

    private void publish(OutboxMessage message) {
        try {
            kafka.send(message.topic(), message.aggregateId(), message.payload())
                    .get(10, TimeUnit.SECONDS);

            outboxEventRepository.markPublished(message.id());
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

        outboxEventRepository.scheduleRetry(message.id(), nextAttempt, error);

        log.warn("Outbox event {} publish attempt {} failed; retry scheduled in {} seconds",
                message.id(), message.attempts(), retryDelaySeconds, exception);
    }
}
