package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.event.NotificationEventType;
import com.bycrafter.notificationmanager.service.contract.EmailTemplateService;
import com.bycrafter.notificationmanager.util.EmailTemplateRenderer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Fallback template used for any event type without a dedicated
 * {@link EmailTemplateService} implementation. Renders the raw body as an escaped
 * plain-text block, preserving the previous generic behavior.
 */
@Component
@RequiredArgsConstructor
public class DefaultEmailTemplateServiceImpl implements EmailTemplateService {

    private final EmailTemplateRenderer emailTemplateRenderer;

    @Override
    public String buildHtmlEmail(NotificationLog notificationLog) {
        return emailTemplateRenderer.render(
                notificationLog.getSubject(),
                notificationLog.getEventType(),
                notificationLog.getBody());
    }

    @Override
    public Set<NotificationEventType> getSupportedEventTypes() {
        return Set.of(NotificationEventType.UNKNOWN);
    }
}
