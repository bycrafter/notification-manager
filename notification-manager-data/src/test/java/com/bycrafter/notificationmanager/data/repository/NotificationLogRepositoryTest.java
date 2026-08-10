package com.bycrafter.notificationmanager.data.repository;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.data.entity.NotificationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import reactor.test.StepVerifier;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@DataMongoTest
class NotificationLogRepositoryTest {

    @SpringBootConfiguration
    @AutoConfigurationPackage
    static class TestConfig {
    }

    @Autowired
    private NotificationLogRepository repository;

    @Test
    void givenSavedNotificationLog_whenExistsByEventId_thenReturnsTrue() {
        // given
        UUID eventId = UUID.randomUUID();
        NotificationLog log = NotificationLog.builder()
                .eventId(eventId)
                .eventType("CONFERENCE_CREATED")
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference Created")
                .body("{}")
                .status(NotificationStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        // when / then
        StepVerifier.create(repository.save(log)
                        .then(repository.existsByEventId(eventId)))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    void givenUnknownEventId_whenExistsByEventId_thenReturnsFalse() {
        // when / then
        StepVerifier.create(repository.existsByEventId(UUID.randomUUID()))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    void givenSavedNotificationLog_whenFindByEventId_thenReturnsLog() {
        // given
        UUID eventId = UUID.randomUUID();
        NotificationLog log = NotificationLog.builder()
                .eventId(eventId)
                .eventType("CONFERENCE_CANCELLED")
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference Cancelled")
                .body("{}")
                .status(NotificationStatus.SUCCESS)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        // when / then
        StepVerifier.create(repository.save(log)
                        .then(repository.findByEventId(eventId)))
                .expectNextMatches(found -> found.getEventType().equals("CONFERENCE_CANCELLED"))
                .verifyComplete();
    }

    @Test
    void givenMultipleCreatedLogsForConference_whenFindFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNull_thenReturnsMostRecentSuccessfulCreatedLog() {
        // given
        String conferenceId = "conf-" + UUID.randomUUID();
        NotificationLog olderCreatedLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .conferenceId(conferenceId)
                .eventType("CONFERENCE_CREATED")
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference Created")
                .body("{}")
                .status(NotificationStatus.SUCCESS)
                .providerEventId("g-event-created-old")
                .createdAt(LocalDateTime.now().minusHours(2))
                .updatedAt(LocalDateTime.now().minusHours(2))
                .build();
        NotificationLog newerCreatedLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .conferenceId(conferenceId)
                .eventType("CONFERENCE_CREATED")
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference Created")
                .body("{}")
                .status(NotificationStatus.SUCCESS)
                .providerEventId("g-event-created-new")
                .createdAt(LocalDateTime.now().minusHours(1))
                .updatedAt(LocalDateTime.now().minusHours(1))
                .build();
        NotificationLog updatedLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .conferenceId(conferenceId)
                .eventType("CONFERENCE_UPDATED")
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference Updated")
                .body("{}")
                .status(NotificationStatus.SUCCESS)
                .providerEventId("g-event-updated")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        // when / then - even though updatedLog is the most recent overall, the lookup must be
        // restricted to the original CONFERENCE_CREATED/SUCCESS record for the conference.
        StepVerifier.create(repository.saveAll(List.of(olderCreatedLog, newerCreatedLog, updatedLog))
                        .then(repository.findFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNullOrderByCreatedAtDesc(
                                conferenceId, "CONFERENCE_CREATED", NotificationStatus.SUCCESS)))
                .expectNextMatches(found -> found.getProviderEventId().equals("g-event-created-new"))
                .verifyComplete();
    }

    @Test
    void givenCreatedLogWithoutSuccessStatus_whenFindFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNull_thenReturnsEmpty() {
        // given
        String conferenceId = "conf-" + UUID.randomUUID();
        NotificationLog failedCreatedLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .conferenceId(conferenceId)
                .eventType("CONFERENCE_CREATED")
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference Created")
                .body("{}")
                .status(NotificationStatus.FAILED)
                .providerEventId("g-event-created")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        // when / then
        StepVerifier.create(repository.save(failedCreatedLog)
                        .then(repository.findFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNullOrderByCreatedAtDesc(
                                conferenceId, "CONFERENCE_CREATED", NotificationStatus.SUCCESS)))
                .verifyComplete();
    }

    @Test
    void givenNoLogsForConference_whenFindFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNull_thenReturnsEmpty() {
        // when / then
        StepVerifier.create(repository.findFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNullOrderByCreatedAtDesc(
                        "unknown-conference", "CONFERENCE_CREATED", NotificationStatus.SUCCESS))
                .verifyComplete();
    }
}
