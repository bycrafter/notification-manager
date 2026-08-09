package com.bycrafter.notificationmanager.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

/**
 * Converts the structured event metadata (body) to/from its persisted JSON string
 * representation. Used by MapStruct mappers via {@code uses = NotificationBodyConverter.class}.
 */
@Slf4j
@Component
public class NotificationBodyConverter {

    private final ObjectMapper objectMapper;

    public NotificationBodyConverter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String toJson(Map<String, Object> body) {
        if (body == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            log.warn("Failed to serialize notification body to JSON", e);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> toMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            log.warn("Failed to deserialize notification body from JSON", e);
            return Map.of();
        }
    }
}
