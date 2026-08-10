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
 * Builds a clean, human-readable HTML body for conference lifecycle events
 * ({@code CONFERENCE_CREATED} / {@code CONFERENCE_UPDATED} / {@code CONFERENCE_CANCELLED}),
 * replacing the raw JSON payload dump with a formatted title/time/location layout. The
 * cancelled variant is prefixed with a clear cancellation banner.
 */
@Component
@RequiredArgsConstructor
public class ConferenceEmailTemplateServiceImpl implements EmailTemplateService {

    private static final String CANCELLED_BANNER = "<div style=\"background-color:#FEF2F2; border:1px solid #FCA5A5; border-radius:8px; "
            + "padding:12px 16px; margin-bottom:16px; color:#B91C1C; font-size:14px; font-weight:600;\">"
            + "This conference has been cancelled."
            + "</div>";

    private final EmailTemplateRenderer emailTemplateRenderer;
    private final NotificationBodyConverter notificationBodyConverter;

    @Override
    public String buildHtmlEmail(NotificationLog notificationLog) {
        Map<String, Object> body = notificationBodyConverter.toMap(notificationLog.getBody());
        String title = stringValue(body.get("title"));
        String location = stringValue(body.get("location"));
        String formattedStartTime = emailTemplateRenderer.formatEpochMillis(body.get("startTime"));
        String formattedEndTime = emailTemplateRenderer.formatEpochMillis(body.get("endTime"));
        String joinLink = stringValue(body.get("virtualProviderJoinLink"));

        String eventType = notificationLog.getEventType();
        boolean includeJoinLink = joinLink != null && !joinLink.isBlank()
                && (NotificationEventType.CONFERENCE_CREATED.name().equals(eventType)
                        || NotificationEventType.CONFERENCE_UPDATED.name().equals(eventType));

        String htmlBody = buildConferenceEventBody(title, location, formattedStartTime, formattedEndTime,
                includeJoinLink ? joinLink : null);
        if (NotificationEventType.CONFERENCE_CANCELLED.name().equals(eventType)) {
            htmlBody = CANCELLED_BANNER + htmlBody;
        }

        return emailTemplateRenderer.renderWithHtmlBody(
                notificationLog.getSubject(),
                eventType,
                htmlBody);
    }

    @Override
    public Set<NotificationEventType> getSupportedEventTypes() {
        return Set.of(
                NotificationEventType.CONFERENCE_CREATED,
                NotificationEventType.CONFERENCE_UPDATED,
                NotificationEventType.CONFERENCE_CANCELLED);
    }

    private String buildConferenceEventBody(String title, String location, String formattedStartTime, String formattedEndTime, String joinLink) {
        String safeTitle = emailTemplateRenderer.escapeHtml(title);
        String safeLocation = emailTemplateRenderer.escapeHtml(emailTemplateRenderer.formatLocation(location));

        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\">"
                + emailTemplateRenderer.detailRow("Title", safeTitle)
                + emailTemplateRenderer.detailRow("Start Time", formattedStartTime)
                + emailTemplateRenderer.detailRow("End Time", formattedEndTime)
                + emailTemplateRenderer.detailRow("Location", safeLocation)
                + (joinLink == null ? "" : emailTemplateRenderer.linkDetailRow("Join Link", joinLink))
                + "</table>";
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
