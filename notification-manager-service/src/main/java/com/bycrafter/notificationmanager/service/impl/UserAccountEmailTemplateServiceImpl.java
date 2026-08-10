package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.event.NotificationEventType;
import com.bycrafter.notificationmanager.service.contract.EmailTemplateService;
import com.bycrafter.notificationmanager.util.EmailTemplateRenderer;
import com.bycrafter.notificationmanager.util.NotificationBodyConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * Builds the dedicated welcome-email body for the {@code USER_CREATED} event,
 * embedding the auto-generated temporary password and a clickable login link.
 */
@Component
@RequiredArgsConstructor
public class UserAccountEmailTemplateServiceImpl implements EmailTemplateService {

    private final EmailTemplateRenderer emailTemplateRenderer;
    private final NotificationBodyConverter notificationBodyConverter;

    @Override
    public String buildHtmlEmail(NotificationLog notificationLog) {
        Map<String, Object> body = notificationBodyConverter.toMap(notificationLog.getBody());
        String username = stringValue(body.get("username"));
        String rawPassword = stringValue(body.get("rawPassword"));
        String loginUrl = stringValue(body.get("loginUrl"));

        String htmlBody = buildAccountCreatedBody(username, rawPassword, loginUrl);
        return emailTemplateRenderer.renderWithHtmlBody(
                notificationLog.getSubject(),
                notificationLog.getEventType(),
                htmlBody);
    }

    @Override
    public Set<NotificationEventType> getSupportedEventTypes() {
        return Set.of(NotificationEventType.USER_CREATED);
    }

    private String buildAccountCreatedBody(String username, String rawPassword, String loginUrl) {
        String safeUsername = emailTemplateRenderer.escapeHtml(username);
        String safePassword = emailTemplateRenderer.escapeHtml(rawPassword);
        String safeLoginUrl = emailTemplateRenderer.escapeHtml(loginUrl);

        return "<p>Hello " + (safeUsername == null ? "" : safeUsername) + ",</p>"
                + "<p>Your ByCrafter account has been created. Use the temporary password below to log in "
                + "- you will be asked to set a new password immediately after.</p>"
                + "<p><strong>Temporary password:</strong> " + (safePassword == null ? "" : safePassword) + "</p>"
                + "<p><a href=\"" + (safeLoginUrl == null ? "" : safeLoginUrl) + "\">Click here to log in</a></p>";
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
