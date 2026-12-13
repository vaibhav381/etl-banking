package com.example.banking.slam.messaging;

public record FileUploadedEvent(
        String fileId,
        String fileName,
        String reportingPeriod,
        String bucket,
        String objectKey
) {
}
