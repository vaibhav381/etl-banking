package com.example.banking.etl.messaging;
import com.example.banking.etl.service.EtlFileProcessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
@Component
public class FileUploadedListener {
    private final ObjectMapper mapper;
    private final EtlFileProcessor processor;
    public FileUploadedListener(ObjectMapper mapper,EtlFileProcessor processor) { this.mapper=mapper; this.processor=processor; }

    @KafkaListener(topics="file-upload-events",groupId="etl-service")
    public void onMessage(String message) throws Exception {
        processor.process(mapper.readValue(message,FileUploadedEvent.class));
    }

    @KafkaListener(topics = "file-upload-events", groupId="etl-service")
    public void onMessage(FileUploadedEvent event) throws Exception {
        processor.process(event);
    }
}
