package com.bycrafter.notificationmanager.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.Year;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Renders the sakai-vue styled HTML email template used by notification emails.
 * Loads the template once at construction and fills placeholders on each render call.
 */
@Slf4j
@Component
public class EmailTemplateService {

    private static final String TEMPLATE_PATH = "templates/email/notification-email.html";
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final String template;

    public EmailTemplateService() {
        this.template = loadTemplate();
    }

    public String render(String subject, String eventType, String body) {
        String safeBody = escapeHtml(body);
        return renderWithHtmlBody(subject, eventType, safeBody);
    }

    /**
     * Renders the template with a caller-supplied HTML body fragment (NOT escaped).
     * Only use with body content that is either static or has already had its own
     * dynamic parts escaped (see {@link #buildAccountCreatedBody}).
     */
    public String renderWithHtmlBody(String subject, String eventType, String htmlBody) {
        String safeSubject = escapeHtml(subject);
        String safeEventType = escapeHtml(eventType);

        return template
                .replace("{{subject}}", safeSubject == null ? "" : safeSubject)
                .replace("{{eventType}}", safeEventType == null ? "General" : safeEventType)
                .replace("{{body}}", htmlBody == null ? "" : htmlBody)
                .replace("{{year}}", String.valueOf(Year.now().getValue()));
    }

    /**
     * Builds the dedicated welcome-email body for the {@code USER_CREATED} event,
     * embedding the auto-generated temporary password and a clickable login link.
     */
    public String buildAccountCreatedBody(String username, String rawPassword, String loginUrl) {
        String safeUsername = escapeHtml(username);
        String safePassword = escapeHtml(rawPassword);
        String safeLoginUrl = escapeHtml(loginUrl);

        return "<p>Hello " + (safeUsername == null ? "" : safeUsername) + ",</p>"
                + "<p>Your ByCrafter account has been created. Use the temporary password below to log in "
                + "- you will be asked to set a new password immediately after.</p>"
                + "<p><strong>Temporary password:</strong> " + (safePassword == null ? "" : safePassword) + "</p>"
                + "<p><a href=\"" + (safeLoginUrl == null ? "" : safeLoginUrl) + "\">Click here to log in</a></p>";
    }

    /**
     * Builds a clean, human-readable HTML body for conference lifecycle events
     * ({@code CONFERENCE_CREATED} / {@code CONFERENCE_UPDATED}), replacing the raw
     * JSON payload dump with a formatted title/time/location layout.
     */
    public String buildConferenceEventBody(String title, String location, Long startTime, Long endTime) {
        String safeTitle = escapeHtml(title);
        String safeLocation = escapeHtml(formatLocation(location));
        String formattedStartTime = escapeHtml(formatEpochMillis(startTime));
        String formattedEndTime = escapeHtml(formatEpochMillis(endTime));

        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\">"
                + detailRow("Title", safeTitle)
                + detailRow("Start Time", formattedStartTime)
                + detailRow("End Time", formattedEndTime)
                + detailRow("Location", safeLocation)
                + "</table>";
    }

    /**
     * Builds the HTML body for the {@code CONFERENCE_CANCELLED} event: the same
     * formatted title/time/location layout as {@link #buildConferenceEventBody}, prefixed
     * with a clear cancellation banner so recipients immediately see the conference is off.
     */
    public String buildConferenceCancelledBody(String title, String location, Long startTime, Long endTime) {
        String cancelledBanner = "<div style=\"background-color:#FEF2F2; border:1px solid #FCA5A5; border-radius:8px; "
                + "padding:12px 16px; margin-bottom:16px; color:#B91C1C; font-size:14px; font-weight:600;\">"
                + "This conference has been cancelled."
                + "</div>";
        return cancelledBanner + buildConferenceEventBody(title, location, startTime, endTime);
    }

    private String detailRow(String label, String value) {
        return "<tr>"
                + "<td style=\"padding:6px 12px 6px 0; color:#64748B; font-size:14px; font-weight:600; white-space:nowrap; vertical-align:top;\">"
                + label + ":</td>"
                + "<td style=\"padding:6px 0; color:#1E293B; font-size:14px;\">" + (value == null ? "" : value) + "</td>"
                + "</tr>";
    }

    private String formatLocation(String location) {
        return (location == null || location.isBlank()) ? "Online" : location;
    }

    private String formatEpochMillis(Long epochMillis) {
        if (epochMillis == null) {
            return "N/A";
        }
        return DATE_TIME_FORMATTER
                .withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochMilli(epochMillis));
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return null;
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String loadTemplate() {
        try (InputStream inputStream = new ClassPathResource(TEMPLATE_PATH).getInputStream()) {
            return StreamUtils.copyToString(inputStream, StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("Failed to load email template from {}", TEMPLATE_PATH, e);
            throw new IllegalStateException("Unable to load email template: " + TEMPLATE_PATH, e);
        }
    }
}
