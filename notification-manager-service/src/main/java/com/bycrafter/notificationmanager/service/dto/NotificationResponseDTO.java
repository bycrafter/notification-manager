package com.bycrafter.notificationmanager.service.dto;

import com.bycrafter.notificationmanager.data.entity.NotificationStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Response representation of a persisted {@code NotificationLog}.
 */
public record NotificationResponseDTO(
        String id,
        UUID eventId,
        String eventType,
        List<String> recipientEmails,
        String subject,
        NotificationStatus status,
        String errorMessage,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
