package com.example.banking.slam.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class FileAuditRepository {

    private final JdbcTemplate jdbc;

    public FileAuditRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void save(
            String fileId,
            String fileName,
            String reportingPeriod,
            String submissionType,
            String bucket,
            String objectKey
    ) {
        jdbc.update(
                """
                INSERT INTO file_audit
                    (file_id, file_name, reporting_period, submission_type, bucket_name, object_key, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                fileId, fileName, reportingPeriod, submissionType, bucket, objectKey, "UPLOADED"
        );
    }
}
