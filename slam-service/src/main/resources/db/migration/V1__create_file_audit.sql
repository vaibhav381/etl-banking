CREATE TABLE file_audit (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    file_id VARCHAR(36) NOT NULL UNIQUE,
    file_name VARCHAR(255) NOT NULL,
    reporting_period VARCHAR(6) NOT NULL,
    submission_type VARCHAR(30) NOT NULL,
    bucket_name VARCHAR(100) NOT NULL,
    object_key VARCHAR(700) NOT NULL,
    status VARCHAR(40) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
