package com.bycrafter.notificationmanager.event;

/**
 * Enumerates every notification event type known to this service. Used to resolve the
 * dedicated {@link com.bycrafter.notificationmanager.service.contract.EmailTemplateService}
 * implementation responsible for rendering that event's email body.
 */
public enum NotificationEventType {

    USER_CREATED,
    CONFERENCE_CREATED,
    CONFERENCE_UPDATED,
    CONFERENCE_CANCELLED,
    SLOT_REQUEST_CREATED,
    SLOT_REQUEST_RESOLVED,
    UNKNOWN;

    /**
     * Resolves the raw {@code eventType} string carried by the event payload into a
     * {@link NotificationEventType}, falling back to {@link #UNKNOWN} for null or
     * unrecognized values instead of throwing.
     */
    public static NotificationEventType fromCode(String code) {
        if (code == null) {
            return UNKNOWN;
        }
        try {
            return NotificationEventType.valueOf(code);
        } catch (IllegalArgumentException e) {
            return UNKNOWN;
        }
    }
}
