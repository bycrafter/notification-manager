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
 * Low-level rendering engine for the sakai-vue styled HTML email template used by
 * notification emails. Loads the template once at construction, fills the shared
 * placeholders on each render call, and exposes reusable HTML-building helpers
 * (escaping, detail rows, timestamp/location formatting) consumed by the
 * per-event-type {@link com.bycrafter.notificationmanager.service.contract.EmailTemplateService}
 * implementations. This class holds no event-type specific knowledge.
 */
@Slf4j
@Component
public class EmailTemplateRenderer {

    private static final String TEMPLATE_PATH = "templates/email/notification-email.html";
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final String template;

    public EmailTemplateRenderer() {
        this.template = loadTemplate();
    }

    public String render(String subject, String eventType, String body) {
        String safeBody = escapeHtml(body);
        return renderWithHtmlBody(subject, eventType, safeBody);
    }

    /**
     * Renders the template with a caller-supplied HTML body fragment (NOT escaped).
     * Only use with body content that is either static or has already had its own
     * dynamic parts escaped by the caller.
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
     * Builds a single label/value row for the two-column detail table layout shared
     * by the event-specific email bodies (e.g. conference/slot-request details).
     */
    public String detailRow(String label, String value) {
        return "<tr>"
                + "<td style=\"padding:6px 12px 6px 0; color:#64748B; font-size:14px; font-weight:600; white-space:nowrap; vertical-align:top;\">"
                + label + ":</td>"
                + "<td style=\"padding:6px 0; color:#1E293B; font-size:14px;\">" + (value == null ? "" : value) + "</td>"
                + "</tr>";
    }

    /**
     * Builds a label/value detail row whose value is rendered as a clickable link,
     * sharing the same layout as {@link #detailRow(String, String)}. The URL is
     * escaped both as the {@code href} attribute and as the visible link text.
     */
    public String linkDetailRow(String label, String url) {
        String safeUrl = escapeHtml(url);
        String value = "<a href=\"" + safeUrl + "\" style=\"color:#2563EB; text-decoration:underline;\">" + safeUrl + "</a>";
        return detailRow(label, value);
    }

    public String formatLocation(String location) {
        return (location == null || location.isBlank()) ? "Online" : location;
    }

    public String formatEpochMillis(Long epochMillis) {
        if (epochMillis == null) {
            return "N/A";
        }
        return DATE_TIME_FORMATTER
                .withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochMilli(epochMillis));
    }

    /**
     * Convenience overload accepting the raw {@link Object} value pulled from a
     * deserialized event body map (e.g. {@code Integer}, {@code Long}, {@code String}).
     */
    public String formatEpochMillis(Object rawEpochMillis) {
        return formatEpochMillis(toLong(rawEpochMillis));
    }

    public String escapeHtml(String value) {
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

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            log.warn("Unable to parse timestamp value: {}", value);
            return null;
        }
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
