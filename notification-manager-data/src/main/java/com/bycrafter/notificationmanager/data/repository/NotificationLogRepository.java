package com.bycrafter.notificationmanager.data.repository;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface NotificationLogRepository extends ReactiveMongoRepository<NotificationLog, String> {

    Mono<Boolean> existsByEventId(UUID eventId);

    Mono<NotificationLog> findByEventId(UUID eventId);
}
