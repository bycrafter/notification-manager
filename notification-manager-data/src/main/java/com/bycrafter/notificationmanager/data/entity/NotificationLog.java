package com.bycrafter.notificationmanager.data.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document("notification_logs")
public class NotificationLog {

    @Id
    private String id;

    @Indexed(unique = true)
    private UUID eventId;

    private String eventType;

    private List<String> recipientEmails;

    private String subject;

    private String body;

    private NotificationStatus status;

    private String errorMessage;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
