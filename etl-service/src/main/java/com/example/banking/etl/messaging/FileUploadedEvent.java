package com.example.banking.etl.messaging;
public record FileUploadedEvent(String fileId,String fileName,String reportingPeriod,String bucket,String objectKey) {}
