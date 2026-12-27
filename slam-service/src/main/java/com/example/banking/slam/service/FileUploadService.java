package com.example.banking.slam.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.util.Map;
import java.util.UUID;

@Service
public class FileUploadService {

    private final S3Client s3;
    private final FileUploadTransactionService uploadTransactionService;
    private final String bucket;

    public FileUploadService(
            S3Client s3,
            FileUploadTransactionService uploadTransactionService,
            @Value("${app.s3.bucket}") String bucket
    ) {
        this.s3 = s3;
        this.uploadTransactionService = uploadTransactionService;
        this.bucket = bucket;
    }

    public Map<String, Object> upload(MultipartFile file, String period, String type) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }

        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase().endsWith(".csv")) {
            throw new IllegalArgumentException("Only CSV files are accepted");
        }
        if (period == null || !period.matches("\\d{4}(0[1-9]|1[0-2])")) {
            throw new IllegalArgumentException("reportingPeriod must be a valid month in YYYYMM format");
        }

        String id = UUID.randomUUID().toString();
        String key = period + "/" + id + "/" + name;

        try {
            s3.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .contentType("text/csv")
                            .build(),
                    RequestBody.fromBytes(file.getBytes())
            );
        } catch (Exception exception) {
            throw new IllegalStateException("S3 upload failed: " + exception.getMessage(), exception);
        }

        // The S3 call is deliberately outside the database transaction.
        // The audit row and outbox row are committed atomically together.
        uploadTransactionService.recordUploadAndOutboxEvent(
                id, name, period, type, bucket, key
        );

        return Map.of(
                "fileId", id,
                "fileName", name,
                "reportingPeriod", period,
                "status", "UPLOADED_EVENT_QUEUED"
        );
    }
}
