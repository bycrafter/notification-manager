package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.service.contract.GoogleCalendarService;
import com.google.api.client.util.DateTime;
import com.google.api.services.calendar.Calendar;
import com.google.api.services.calendar.model.Event;
import com.google.api.services.calendar.model.EventAttendee;
import com.google.api.services.calendar.model.EventDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GoogleCalendarServiceImpl implements GoogleCalendarService {

    private final Calendar calendarService;
    private static final String PRIMARY_CALENDAR = "primary";

    /**
     * OLUŞTURMA: NotificationLog ve body içinden parse edilmiş Map'i kullanarak etkinliği reaktif olarak oluşturur.
     */
    public Mono<String> createCalendarEvent(NotificationLog logData, Map<String, Object> parsedBody) {
        return Mono.fromCallable(() -> {
                    Event event = new Event();

                    event.setSummary(parsedBody.get("title").toString());
                    event.setDescription(buildDescription(parsedBody));

                    setEventDates(event, parsedBody);
                    setEventAttendees(event, logData);

                    Event createdEvent = calendarService.events().insert(PRIMARY_CALENDAR, event)
                            .setSendNotifications(true)
                            .execute();

                    return createdEvent.getId();

                }).subscribeOn(Schedulers.boundedElastic())
                .doOnSuccess(id -> log.info("Calendar event oluşturuldu. ID: {}", id))
                .doOnError(e -> log.error("Calendar event oluşturulurken hata: {}", e.getMessage()));
    }

    /**
     * GÜNCELLEME: Var olan bir etkinliği reaktif olarak günceller.
     * @param providerEventId Güncellenecek olan etkinliğin Google tarafındaki ID'si
     */
    public Mono<String> updateCalendarEvent(String providerEventId, NotificationLog logData, Map<String, Object> parsedBody) {
        return Mono.fromCallable(() -> {
                    // 1. Önce mevcut etkinliği Google'dan çekiyoruz
                    Event event = calendarService.events().get(PRIMARY_CALENDAR, providerEventId).execute();

                    // 2. Yeni verilerle etkinlik alanlarını güncelliyoruz
                    if (logData.getSubject() != null) {
                        event.setSummary(parsedBody.get("title").toString());
                    }

                    event.setDescription(buildDescription(parsedBody));
                    setEventDates(event, parsedBody);
                    setEventAttendees(event, logData);

                    // 3. Güncelleme isteğini gönderiyoruz
                    Event updatedEvent = calendarService.events().update(PRIMARY_CALENDAR, providerEventId, event)
                            .setSendNotifications(true) // Güncelleme maili gitmesi için
                            .execute();

                    return updatedEvent.getId();

                }).subscribeOn(Schedulers.boundedElastic())
                .doOnSuccess(id -> log.info("Calendar event başarıyla güncellendi. ID: {}", id))
                .doOnError(e -> log.error("Calendar event güncellenirken hata: {}", e.getMessage()));
    }

    /**
     * İPTAL/SİLME: Var olan bir etkinliği reaktif olarak iptal eder.
     * @param providerEventId İptal edilecek olan etkinliğin Google tarafındaki ID'si
     */
    public Mono<Void> cancelCalendarEvent(String providerEventId) {
        return Mono.fromCallable(() -> {
                    calendarService.events().delete(PRIMARY_CALENDAR, providerEventId)
                            .setSendNotifications(true) // Katılımcılara "İptal Edildi" maili gitmesi için
                            .execute();

                    return (Void) null; // Mono<Void> için null dönmemiz gerekiyor

                }).subscribeOn(Schedulers.boundedElastic())
                .doOnSuccess(unused -> log.info("Calendar event iptal edildi. ID: {}", providerEventId))
                .doOnError(e -> log.error("Calendar event iptal edilirken hata: {}", e.getMessage()));
    }

    // --- YARDIMCI (HELPER) METOTLAR ---
    // Kod tekrarını önlemek için ortak işlemleri ayırdık

    private String buildDescription(Map<String, Object> parsedBody) {
        String description = parsedBody.containsKey("description") ? (String) parsedBody.get("description") : "";
        String joinLink = parsedBody.containsKey("virtualProviderJoinLink") ? (String) parsedBody.get("virtualProviderJoinLink") : null;

        if (joinLink != null && !joinLink.isBlank()) {
            description += "\n\nJoin Link: " + joinLink;
        }
        return description;
    }

    private void setEventDates(Event event, Map<String, Object> parsedBody) {
        Long startEpochMillis = toEpochMillis(parsedBody.get("startTime"));
        Long endEpochMillis = toEpochMillis(parsedBody.get("endTime"));
        String zoneId = ZoneId.systemDefault().getId();

        if (startEpochMillis != null) {
            event.setStart(new EventDateTime()
                    .setDateTime(new DateTime(startEpochMillis))
                    .setTimeZone(zoneId));
        }

        if (endEpochMillis != null) {
            event.setEnd(new EventDateTime()
                    .setDateTime(new DateTime(endEpochMillis))
                    .setTimeZone(zoneId));
        }
    }

    private Long toEpochMillis(Object rawValue) {
        if (rawValue == null) {
            return null;
        }
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(rawValue));
        } catch (NumberFormatException e) {
            log.warn("Unable to parse event timestamp value: {}", rawValue);
            return null;
        }
    }

    private void setEventAttendees(Event event, NotificationLog logData) {
        if (logData.getRecipientEmails() != null && !logData.getRecipientEmails().isEmpty()) {
            List<EventAttendee> attendees = logData.getRecipientEmails().stream()
                    .map(email -> new EventAttendee().setEmail(email))
                    .collect(Collectors.toList());
            event.setAttendees(attendees);
        }
    }
}