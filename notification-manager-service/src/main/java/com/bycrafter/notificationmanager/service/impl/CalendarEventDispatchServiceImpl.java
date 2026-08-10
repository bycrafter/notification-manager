package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.data.entity.NotificationStatus;
import com.bycrafter.notificationmanager.data.repository.NotificationLogRepository;
import com.bycrafter.notificationmanager.event.NotificationEventType;
import com.bycrafter.notificationmanager.service.contract.CalendarEventDispatchService;
import com.bycrafter.notificationmanager.service.contract.GoogleCalendarService;
import com.bycrafter.notificationmanager.util.NotificationBodyConverter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CalendarEventDispatchServiceImpl implements CalendarEventDispatchService {

    private static final String MEET_PROVIDER_VENDOR = "MEET";

    private final GoogleCalendarService googleCalendarService;
    private final NotificationLogRepository notificationLogRepository;
    private final NotificationBodyConverter notificationBodyConverter;

    @Override
    public Mono<Void> dispatch(NotificationLog notificationLog) {
        NotificationEventType eventType = NotificationEventType.fromCode(notificationLog.getEventType());
        Map<String, Object> parsedBody = notificationBodyConverter.toMap(notificationLog.getBody());

        Mono<Void> operation = switch (eventType) {
            case CONFERENCE_CREATED -> createEvent(notificationLog, parsedBody);
            case CONFERENCE_UPDATED -> upsertEvent(notificationLog, parsedBody);
            case CONFERENCE_CANCELLED -> cancelEvent(notificationLog);
            default -> Mono.empty();
        };

        return operation.onErrorResume(e -> {
            log.error("Calendar dispatch failed for eventId={}, eventType={}: {}",
                    notificationLog.getEventId(), notificationLog.getEventType(), e.getMessage(), e);
            return Mono.empty();
        });
    }

    /**
     * When the event body already carries a {@code providerEventId} for provider {@code MEET},
     * the calendar event was already created during join-link provisioning in conference-manager
     * (Google Meet links are generated via a real Calendar API event). Creating another calendar
     * event here would just duplicate it, so we skip the {@link GoogleCalendarService} call and
     * only persist the incoming id, so update/cancel can still resolve it later.
     */
    private Mono<Void> createEvent(NotificationLog notificationLog, Map<String, Object> parsedBody) {
        String incomingProviderEventId = stringValue(parsedBody.get("providerEventId"));
        String providerVendor = stringValue(parsedBody.get("providerVendor"));

        if (incomingProviderEventId != null && MEET_PROVIDER_VENDOR.equals(providerVendor)) {
            log.info("providerEventId={} already provisioned by provider={} for eventId={}; skipping calendar dispatch",
                    incomingProviderEventId, providerVendor, notificationLog.getEventId());
            return persistProviderEventId(notificationLog, incomingProviderEventId);
        }

        return googleCalendarService.createCalendarEvent(notificationLog, parsedBody)
                .flatMap(providerEventId -> persistProviderEventId(notificationLog, providerEventId));
    }

    private String stringValue(Object rawValue) {
        if (rawValue == null) {
            return null;
        }
        String value = rawValue.toString();
        return value.isBlank() ? null : value;
    }

    /**
     * NOTE: a {@code Mono<Void>} never emits an {@code onNext} signal even when it completes
     * successfully, so chaining {@code .switchIfEmpty(...)} directly after a
     * {@code Mono<Void>}-returning flatMap would incorrectly re-trigger the fallback branch on
     * every successful call. Wrapping the resolved id in an {@link Optional} lets us branch on
     * presence/absence up front, before any {@code Mono<Void>} side effect runs.
     */
    private Mono<Void> upsertEvent(NotificationLog notificationLog, Map<String, Object> parsedBody) {
        return resolveExistingProviderEventId(notificationLog)
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(existingProviderEventId -> existingProviderEventId
                        .map(id -> googleCalendarService.updateCalendarEvent(id, notificationLog, parsedBody)
                                .flatMap(providerEventId -> persistProviderEventId(notificationLog, providerEventId)))
                        .orElseGet(() -> {
                            log.warn("No providerEventId found for eventId={}, conferenceId={} on update, creating a new calendar event instead",
                                    notificationLog.getEventId(), notificationLog.getConferenceId());
                            return createEvent(notificationLog, parsedBody);
                        }));
    }

    private Mono<Void> cancelEvent(NotificationLog notificationLog) {
        return resolveExistingProviderEventId(notificationLog)
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(existingProviderEventId -> existingProviderEventId
                        .map(googleCalendarService::cancelCalendarEvent)
                        .orElseGet(() -> {
                            log.warn("No providerEventId found for eventId={}, conferenceId={} on cancel, skipping calendar cancellation",
                                    notificationLog.getEventId(), notificationLog.getConferenceId());
                            return Mono.empty();
                        }));
    }

    /**
     * Resolves the vendor-side event id to operate on for an update/cancel: prefers the
     * id already present on the current log record, otherwise falls back to the most recent
     * log for the same {@code conferenceId} that successfully created a calendar event.
     */
    private Mono<String> resolveExistingProviderEventId(NotificationLog notificationLog) {
        if (notificationLog.getProviderEventId() != null && !notificationLog.getProviderEventId().isBlank()) {
            return Mono.just(notificationLog.getProviderEventId());
        }
        if (notificationLog.getConferenceId() == null || notificationLog.getConferenceId().isBlank()) {
            return Mono.empty();
        }
        return notificationLogRepository
                .findFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNullOrderByCreatedAtDesc(
                        notificationLog.getConferenceId(),
                        NotificationEventType.CONFERENCE_CREATED.name(),
                        NotificationStatus.SUCCESS)
                .map(NotificationLog::getProviderEventId);
    }

    private Mono<Void> persistProviderEventId(NotificationLog notificationLog, String providerEventId) {
        notificationLog.setProviderEventId(providerEventId);
        notificationLog.setUpdatedAt(LocalDateTime.now());
        return notificationLogRepository.save(notificationLog).then();
    }
}
