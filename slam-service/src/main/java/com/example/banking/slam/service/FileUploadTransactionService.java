package com.example.banking.slam.service;

import com.example.banking.slam.messaging.FileUploadedEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class FileUploadTransactionService {

    private static final String FILE_UPLOAD_TOPIC = "file-upload-events";

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public FileUploadTransactionService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void recordUploadAndOutboxEvent(
            String fileId,
            String fileName,
            String reportingPeriod,
            String submissionType,
            String bucket,
            String objectKey
    ) {
        FileUploadedEvent event = new FileUploadedEvent(
                fileId, fileName, reportingPeriod, bucket, objectKey
        );

        final String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize file-upload event", exception);
        }

        jdbc.update(
                """
                INSERT INTO file_audit
                    (file_id, file_name, reporting_period, submission_type, bucket_name, object_key, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                fileId, fileName, reportingPeriod, submissionType, bucket, objectKey, "UPLOADED"
        );

        jdbc.update(
                """
                INSERT INTO outbox_event
                    (id, aggregate_id, event_type, topic, event_payload, status)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID().toString(),
                fileId,
                "FILE_UPLOADED",
                FILE_UPLOAD_TOPIC,
                payload,
                "PENDING"
        );
    }
}
