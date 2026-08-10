package com.bycrafter.notificationmanager.service.contract;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import reactor.core.publisher.Mono;

/**
 * Orchestrates the Google Calendar side effect for conference lifecycle events
 * ({@code CONFERENCE_CREATED} / {@code CONFERENCE_UPDATED} / {@code CONFERENCE_CANCELLED}).
 * Resolves the correct {@link GoogleCalendarService} operation based on the event type
 * and the previously stored {@code providerEventId}, then persists the vendor-issued event id
 * back onto the {@link NotificationLog} for later reference. On {@code CONFERENCE_CREATED}, if
 * the event body already carries a {@code providerEventId} for provider {@code MEET}, the
 * calendar event was already created during join-link provisioning in conference-manager, so
 * this step is skipped entirely (only the id is persisted) to avoid a duplicate calendar event.
 * Failures are handled internally and MUST NOT propagate to the caller, so a Google Calendar
 * outage never blocks email dispatch or crashes the message consumer.
 */
public interface CalendarEventDispatchService {

    Mono<Void> dispatch(NotificationLog notificationLog);
}
