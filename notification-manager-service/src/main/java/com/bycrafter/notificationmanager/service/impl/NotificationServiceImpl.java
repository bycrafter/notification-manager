package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.data.entity.NotificationStatus;
import com.bycrafter.notificationmanager.data.repository.NotificationLogRepository;
import com.bycrafter.notificationmanager.mapper.NotificationMapper;
import com.bycrafter.notificationmanager.service.contract.CalendarEventDispatchService;
import com.bycrafter.notificationmanager.service.contract.EmailDispatchService;
import com.bycrafter.notificationmanager.service.contract.NotificationService;
import com.bycrafter.notificationmanager.service.dto.EventPayloadDTO;
import com.bycrafter.notificationmanager.service.dto.NotificationServiceDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationLogRepository notificationLogRepository;
    private final NotificationMapper notificationMapper;
    private final EmailDispatchService emailDispatchService;
    private final CalendarEventDispatchService calendarEventDispatchService;

    @Override
    public Mono<Void> processEvent(EventPayloadDTO eventPayloadDTO) {
        NotificationServiceDTO notificationServiceDTO = notificationMapper.toServiceDto(eventPayloadDTO);

        return notificationLogRepository.existsByEventId(notificationServiceDTO.eventId())
                .filter(exists -> !exists)
                .switchIfEmpty(Mono.fromRunnable(() ->
                        log.warn("Duplicate event received, skipping processing. eventId={}", notificationServiceDTO.eventId())))
                .flatMap(exists -> persistAndDispatch(notificationServiceDTO))
                .then();
    }

    private Mono<Void> persistAndDispatch(NotificationServiceDTO notificationServiceDTO) {
        NotificationLog notificationLog = notificationMapper.toEntity(notificationServiceDTO);
        LocalDateTime now = LocalDateTime.now();
        notificationLog.setConferenceId(extractConferenceId(notificationServiceDTO.body()));
        notificationLog.setStatus(NotificationStatus.PENDING);
        notificationLog.setCreatedAt(now);
        notificationLog.setUpdatedAt(now);

        return notificationLogRepository.save(notificationLog)
                .flatMap(savedLog -> Mono.when(
                        emailDispatchService.dispatch(savedLog),
                        calendarEventDispatchService.dispatch(savedLog)));
    }

    /**
     * Pulls {@code conferenceId} out of the raw event body, when present, so it can be used
     * later to correlate CONFERENCE_UPDATED/CONFERENCE_CANCELLED events with the Google Calendar
     * event created for the original CONFERENCE_CREATED event on the same conference.
     */
    private String extractConferenceId(Map<String, Object> body) {
        if (body == null) {
            return null;
        }
        Object conferenceId = body.get("conferenceId");
        return conferenceId == null ? null : String.valueOf(conferenceId);
    }
}
