package com.bycrafter.notificationmanager.service.contract;

import com.bycrafter.notificationmanager.service.dto.EventPayloadDTO;
import reactor.core.publisher.Mono;

public interface NotificationService {

    /**
     * Processes an incoming notification event: enforces idempotency via {@code eventId},
     * persists an initial PENDING log, then dispatches the email asynchronously.
     * The returned {@link Mono} never blocks the calling thread.
     *
     * @param eventPayloadDTO the raw event payload received from the message broker.
     * @return a {@link Mono} that completes once the pipeline has been triggered.
     */
    Mono<Void> processEvent(EventPayloadDTO eventPayloadDTO);
}
