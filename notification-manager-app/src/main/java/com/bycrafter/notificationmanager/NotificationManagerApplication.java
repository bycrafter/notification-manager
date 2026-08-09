package com.bycrafter.notificationmanager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication(scanBasePackages = "com.bycrafter.*")
@EnableAsync
@EnableKafka
public class NotificationManagerApplication {
    private static final Logger log = LoggerFactory.getLogger(NotificationManagerApplication.class);

    static void main(String[] args) {
        log.info("Starting Notification Manager Application...");
        try {
            SpringApplication.run(NotificationManagerApplication.class, args);
        } catch (Exception e) {
            log.error("Application failed to start", e);
            throw e;
        }
    }
}
