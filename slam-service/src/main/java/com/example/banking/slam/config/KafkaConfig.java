package com.example.banking.slam.config;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
@Configuration
public class KafkaConfig {
    @Bean
    NewTopic fileUploadedTopic() { return TopicBuilder.name("file-upload-events").partitions(3).replicas(1).build(); }
}
