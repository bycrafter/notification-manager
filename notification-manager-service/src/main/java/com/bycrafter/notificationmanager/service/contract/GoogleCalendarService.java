package com.bycrafter.notificationmanager.service.contract;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import reactor.core.publisher.Mono;

import java.util.Map;

public interface GoogleCalendarService {
    Mono<String> createCalendarEvent(NotificationLog logData, Map<String, Object> parsedBody);
    Mono<String> updateCalendarEvent(String providerEventId, NotificationLog logData, Map<String, Object> parsedBody);
    Mono<Void> cancelCalendarEvent(String providerEventId);
}
