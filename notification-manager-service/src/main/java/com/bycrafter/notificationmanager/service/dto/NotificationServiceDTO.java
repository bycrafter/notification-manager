package com.bycrafter.notificationmanager.service.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Internal service-layer representation of a notification to be processed.
 */
public record NotificationServiceDTO(
        UUID eventId,
        String eventType,
        List<String> recipientEmails,
        String subject,
        Map<String, Object> body
) {
}
