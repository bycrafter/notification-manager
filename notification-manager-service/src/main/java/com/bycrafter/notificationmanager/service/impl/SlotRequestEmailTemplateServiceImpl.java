package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.event.NotificationEventType;
import com.bycrafter.notificationmanager.service.contract.EmailTemplateService;
import com.bycrafter.notificationmanager.util.EmailTemplateRenderer;
import com.bycrafter.notificationmanager.util.NotificationBodyConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

/**
 * Builds the HTML body for slot-request lifecycle events. {@code SLOT_REQUEST_CREATED}
 * renders a formatted conference/time/requester layout plus the requester-supplied
 * justification and a clickable action link (built from the publisher-generated
 * {@code actionToken}). {@code SLOT_REQUEST_RESOLVED} renders the resolution outcome
 * (approved/rejected) alongside the conference and slot-request identifiers, replacing
 * the previous unstyled raw JSON payload dump for both event types.
 */
@Component
public class SlotRequestEmailTemplateServiceImpl implements EmailTemplateService {

    private static final String APPROVED_BANNER = "<div style=\"background-color:#F0FDF4; border:1px solid #86EFAC; border-radius:8px; "
            + "padding:12px 16px; margin-bottom:16px; color:#15803D; font-size:14px; font-weight:600;\">"
            + "Your slot change request has been approved."
            + "</div>";

    private static final String REJECTED_BANNER = "<div style=\"background-color:#FEF2F2; border:1px solid #FCA5A5; border-radius:8px; "
            + "padding:12px 16px; margin-bottom:16px; color:#B91C1C; font-size:14px; font-weight:600;\">"
            + "Your slot change request has been rejected."
            + "</div>";

    private final EmailTemplateRenderer emailTemplateRenderer;
    private final NotificationBodyConverter notificationBodyConverter;
    private final String actionUrlTemplate;

    public SlotRequestEmailTemplateServiceImpl(
            EmailTemplateRenderer emailTemplateRenderer,
            NotificationBodyConverter notificationBodyConverter,
            @Value("${notification-manager.frontend.slot-request-action-url-template}") String actionUrlTemplate) {
        this.emailTemplateRenderer = emailTemplateRenderer;
        this.notificationBodyConverter = notificationBodyConverter;
        this.actionUrlTemplate = actionUrlTemplate;
    }

    @Override
    public String buildHtmlEmail(NotificationLog notificationLog) {
        Map<String, Object> body = notificationBodyConverter.toMap(notificationLog.getBody());
        String eventType = notificationLog.getEventType();

        String htmlBody = NotificationEventType.SLOT_REQUEST_RESOLVED.name().equals(eventType)
                ? buildSlotRequestResolvedBody(body)
                : buildSlotRequestCreatedBody(body);

        return emailTemplateRenderer.renderWithHtmlBody(
                notificationLog.getSubject(),
                eventType,
                htmlBody);
    }

    @Override
    public Set<NotificationEventType> getSupportedEventTypes() {
        return Set.of(NotificationEventType.SLOT_REQUEST_CREATED, NotificationEventType.SLOT_REQUEST_RESOLVED);
    }

    private String buildSlotRequestCreatedBody(Map<String, Object> body) {
        String requesterUsername = stringValue(body.get("requesterUsername"));
        String conferenceId = stringValue(body.get("conferenceId"));
        String justification = stringValue(body.get("justification"));
        String actionToken = stringValue(body.get("actionToken"));
        String formattedStartTime = emailTemplateRenderer.formatEpochMillis(body.get("requestedStartTime"));
        String formattedEndTime = emailTemplateRenderer.formatEpochMillis(body.get("requestedEndTime"));

        return buildSlotRequestBody(requesterUsername, conferenceId, formattedStartTime, formattedEndTime,
                justification, actionToken);
    }

    private String buildSlotRequestResolvedBody(Map<String, Object> body) {
        String slotRequestId = stringValue(body.get("slotRequestId"));
        String conferenceId = stringValue(body.get("conferenceId"));
        String status = stringValue(body.get("status"));

        String safeSlotRequestId = emailTemplateRenderer.escapeHtml(slotRequestId);
        String safeConferenceId = emailTemplateRenderer.escapeHtml(conferenceId);
        String safeStatus = emailTemplateRenderer.escapeHtml(status);

        String detailsTable = "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\">"
                + emailTemplateRenderer.detailRow("Slot Request", safeSlotRequestId)
                + emailTemplateRenderer.detailRow("Conference", safeConferenceId)
                + emailTemplateRenderer.detailRow("Status", safeStatus)
                + "</table>";

        return resolveBanner(status) + detailsTable;
    }

    private String resolveBanner(String status) {
        if ("APPROVED".equalsIgnoreCase(status)) {
            return APPROVED_BANNER;
        }
        if ("REJECTED".equalsIgnoreCase(status)) {
            return REJECTED_BANNER;
        }
        return "";
    }

    private String buildSlotRequestBody(String requesterUsername, String conferenceId,
                                         String formattedStartTime, String formattedEndTime,
                                         String justification, String actionToken) {
        String safeRequesterUsername = emailTemplateRenderer.escapeHtml(requesterUsername);
        String safeConferenceId = emailTemplateRenderer.escapeHtml(conferenceId);
        String safeJustification = emailTemplateRenderer.escapeHtml(justification);

        String detailsTable = "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\">"
                + emailTemplateRenderer.detailRow("Requested By", safeRequesterUsername)
                + emailTemplateRenderer.detailRow("Conference", safeConferenceId)
                + emailTemplateRenderer.detailRow("Suggested Start", formattedStartTime)
                + emailTemplateRenderer.detailRow("Suggested End", formattedEndTime)
                + "</table>";

        String justificationBlock = "<div style=\"margin-top:16px; padding-top:16px; border-top:1px solid #E5E7EB;\">"
                + "<p style=\"margin:0 0 4px 0; color:#64748B; font-size:14px; font-weight:600;\">Justification</p>"
                + "<p style=\"margin:0; color:#1E293B; font-size:14px; line-height:1.5;\">"
                + (safeJustification == null || safeJustification.isBlank() ? "N/A" : safeJustification)
                + "</p></div>";

        String actionButton = buildActionButton(actionToken);

        return detailsTable + justificationBlock + actionButton;
    }

    private String buildActionButton(String actionToken) {
        if (actionToken == null || actionToken.isBlank()) {
            return "";
        }
        String encodedToken = URLEncoder.encode(actionToken, StandardCharsets.UTF_8);
        String actionUrl = actionUrlTemplate.replace("{token}", encodedToken);
        String safeActionUrl = emailTemplateRenderer.escapeHtml(actionUrl);

        return "<div style=\"margin-top:24px; text-align:center;\">"
                + "<a href=\"" + safeActionUrl + "\" "
                + "style=\"display:inline-block; background-color:#4F46E5; color:#ffffff; font-size:14px; "
                + "font-weight:600; text-decoration:none; padding:12px 28px; border-radius:8px;\">"
                + "Review Request</a></div>";
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
