package com.example.webhookingestion;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class WebhookIngestionApplication {

    public static void main(String[] args) {
        SpringApplication.run(WebhookIngestionApplication.class, args);
    }
}
