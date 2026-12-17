package com.example.banking.slam;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SlamServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(SlamServiceApplication.class, args);
    }
}
