package com.example.banking.slam.service;

import com.example.banking.slam.entity.FileAudit;
import com.example.banking.slam.messaging.FileUploadedEvent;
import com.example.banking.slam.repository.FileAuditRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class FileUploadService {

    private final S3Client s3;
    private final KafkaTemplate<String, String> kafka;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final String bucket;
    private final FileAuditRepository repo;

    public FileUploadService(
            S3Client s3,
            KafkaTemplate<String, String> kafka,
            JdbcTemplate jdbc,
            ObjectMapper objectMapper,
            @Value("${app.s3.bucket}") String bucket,
            FileAuditRepository repo
    ) {
        this.s3 = s3;
        this.kafka = kafka;
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.bucket = bucket;
        this.repo =repo;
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
                    RequestBody.fromInputStream(file.getInputStream(),file.getSize())
            );
        } catch (Exception exception) {
            throw new IllegalStateException("S3 upload failed: " + exception.getMessage(), exception);
        }

        jdbc.update(
                "INSERT INTO file_audit(file_id,file_name,reporting_period,submission_type,bucket_name,object_key,status) VALUES (?,?,?,?,?,?,?)",
                id, name, period, type, bucket, key, "UPLOADED"
        );

        try {
            String eventJson = objectMapper.writeValueAsString(
                    new FileUploadedEvent(id, name, period, bucket, key)
            );
            kafka.send("file-upload-events", id, eventJson).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing file-upload event", exception);
        } catch (Exception exception) {
            throw new IllegalStateException("File was stored, but Kafka event publishing failed", exception);
        }

        return Map.of(
                "fileId", id,
                "fileName", name,
                "reportingPeriod", period,
                "status", "UPLOADED_AND_EVENT_SENT"
        );
    }

    public List<FileAudit> getAllFileAuditDetails(){
        return repo.findAll();
    }
}
