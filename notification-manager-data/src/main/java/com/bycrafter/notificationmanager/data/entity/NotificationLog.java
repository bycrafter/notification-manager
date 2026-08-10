package com.bycrafter.notificationmanager.data.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document("notification_logs")
public class NotificationLog {

    @Id
    private String id;

    @Indexed(unique = true)
    private UUID eventId;

    /**
     * Id of the conference this notification relates to, as carried in the event's body.
     * Used to correlate CONFERENCE_UPDATED/CONFERENCE_CANCELLED events with the
     * {@code providerEventId} produced by the original CONFERENCE_CREATED event.
     */
    @Indexed
    private String conferenceId;

    private String eventType;

    private List<String> recipientEmails;

    private String subject;

    private String body;

    private NotificationStatus status;

    private String errorMessage;

    /**
     * Id of the corresponding event on the vendor's side (e.g. the organizer's Google Calendar
     * event id), populated either by {@code CalendarEventDispatchService} once it successfully
     * creates the event, or carried straight from the source event body when the conference-manager
     * side already provisioned it (e.g. Google Meet). Reused on subsequent update/cancel operations
     * for the same conference.
     */
    private String providerEventId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
