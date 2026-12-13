package com.example.banking.slam.service;

import com.example.banking.slam.messaging.FileUploadedEvent;
import com.example.banking.slam.repository.FileAuditRepository;
import com.example.banking.slam.repository.OutboxEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class FileUploadTransactionService {

    private static final String FILE_UPLOAD_TOPIC = "file-upload-events";

    private final FileAuditRepository fileAuditRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public FileUploadTransactionService(
            FileAuditRepository fileAuditRepository,
            OutboxEventRepository outboxEventRepository,
            ObjectMapper objectMapper
    ) {
        this.fileAuditRepository = fileAuditRepository;
        this.outboxEventRepository = outboxEventRepository;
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

        fileAuditRepository.save(
                fileId, fileName, reportingPeriod, submissionType, bucket, objectKey
        );

        outboxEventRepository.save(
                UUID.randomUUID().toString(),
                fileId,
                "FILE_UPLOADED",
                FILE_UPLOAD_TOPIC,
                payload
        );
    }
}
