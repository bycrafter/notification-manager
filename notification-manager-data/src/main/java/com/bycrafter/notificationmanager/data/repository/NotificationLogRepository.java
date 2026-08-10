package com.bycrafter.notificationmanager.data.repository;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.data.entity.NotificationStatus;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface NotificationLogRepository extends ReactiveMongoRepository<NotificationLog, String> {

    Mono<Boolean> existsByEventId(UUID eventId);

    Mono<NotificationLog> findByEventId(UUID eventId);

    /**
     * Finds the most recently created log for the given conference whose original
     * {@code CONFERENCE_CREATED} event was successfully processed ({@code status = SUCCESS})
     * and already carries a populated {@code providerEventId}. Used to resolve the vendor-side
     * event id for subsequent CONFERENCE_UPDATED/CONFERENCE_CANCELLED events on the same conference.
     */
    Mono<NotificationLog> findFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNullOrderByCreatedAtDesc(
            String conferenceId, String eventType, NotificationStatus status);
}
