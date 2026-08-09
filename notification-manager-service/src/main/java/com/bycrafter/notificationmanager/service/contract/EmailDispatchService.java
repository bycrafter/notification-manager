package com.bycrafter.notificationmanager.service.contract;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import reactor.core.publisher.Mono;

public interface EmailDispatchService {

    /**
     * Renders and sends the notification email(s) for the given (already PENDING-persisted)
     * {@link NotificationLog}, then updates its status to SUCCESS or FAILED. The blocking SMTP
     * send is isolated on a bounded elastic scheduler so event ingestion is never blocked.
     *
     * @param notificationLog the persisted PENDING notification log.
     * @return a {@link Mono} that completes once the status update has been persisted.
     */
    Mono<Void> dispatch(NotificationLog notificationLog);
}
