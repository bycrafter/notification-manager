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
}
