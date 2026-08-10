package com.bycrafter.notificationmanager.service.contract;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.event.NotificationEventType;

import java.util.Set;

/**
 * Strategy contract for building the final HTML email content of a given
 * {@link NotificationLog}. Each implementation owns the layout/body for one or more
 * {@link NotificationEventType}s and is selected at runtime by
 * {@code EmailTemplateServiceFactory}.
 */
public interface EmailTemplateService {

    /**
     * Builds the fully rendered HTML email (ready to be sent) for the given notification.
     */
    String buildHtmlEmail(NotificationLog notificationLog);

    /**
     * The event types this implementation knows how to render.
     */
    Set<NotificationEventType> getSupportedEventTypes();
}
