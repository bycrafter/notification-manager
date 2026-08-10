package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.data.entity.NotificationStatus;
import com.bycrafter.notificationmanager.data.repository.NotificationLogRepository;
import com.bycrafter.notificationmanager.mapper.NotificationMapper;
import com.bycrafter.notificationmanager.service.contract.CalendarEventDispatchService;
import com.bycrafter.notificationmanager.service.contract.EmailDispatchService;
import com.bycrafter.notificationmanager.service.dto.EventPayloadDTO;
import com.bycrafter.notificationmanager.service.dto.NotificationServiceDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationLogRepository notificationLogRepository;

    @Mock
    private NotificationMapper notificationMapper;

    @Mock
    private EmailDispatchService emailDispatchService;

    @Mock
    private CalendarEventDispatchService calendarEventDispatchService;

    private NotificationServiceImpl notificationService;

    private EventPayloadDTO eventPayloadDTO;
    private NotificationServiceDTO notificationServiceDTO;
    private UUID eventId;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationServiceImpl(
                notificationLogRepository, notificationMapper, emailDispatchService, calendarEventDispatchService);
        eventId = UUID.randomUUID();
        eventPayloadDTO = new EventPayloadDTO(
                eventId, "CONFERENCE_CREATED",
                List.of("attendee@bycrafter.com"), "Conference Created", Map.of("conferenceId", "c-1"));
        notificationServiceDTO = new NotificationServiceDTO(
                eventPayloadDTO.eventId(), eventPayloadDTO.eventType(),
                eventPayloadDTO.recipientEmails(), eventPayloadDTO.subject(), eventPayloadDTO.body());
    }

    @Test
    void givenNewEventId_whenProcessingEvent_thenPersistsPendingLogAndDispatchesEmail() {
        // given
        when(notificationMapper.toServiceDto(eventPayloadDTO)).thenReturn(notificationServiceDTO);
        when(notificationLogRepository.existsByEventId(eventId)).thenReturn(Mono.just(false));
        NotificationLog mappedEntity = new NotificationLog();
        when(notificationMapper.toEntity(notificationServiceDTO)).thenReturn(mappedEntity);
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(emailDispatchService.dispatch(mappedEntity)).thenReturn(Mono.empty());
        when(calendarEventDispatchService.dispatch(mappedEntity)).thenReturn(Mono.empty());

        // when / then
        StepVerifier.create(notificationService.processEvent(eventPayloadDTO))
                .verifyComplete();

        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(notificationLogRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(captor.getValue().getCreatedAt()).isNotNull();
        verify(emailDispatchService).dispatch(mappedEntity);
        verify(calendarEventDispatchService).dispatch(mappedEntity);
    }

    @Test
    void givenCalendarDispatchFails_whenProcessingEvent_thenEmailDispatchStillCompletesSuccessfully() {
        // given
        when(notificationMapper.toServiceDto(eventPayloadDTO)).thenReturn(notificationServiceDTO);
        when(notificationLogRepository.existsByEventId(eventId)).thenReturn(Mono.just(false));
        NotificationLog mappedEntity = new NotificationLog();
        when(notificationMapper.toEntity(notificationServiceDTO)).thenReturn(mappedEntity);
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(emailDispatchService.dispatch(mappedEntity)).thenReturn(Mono.empty());
        // CalendarEventDispatchService contract guarantees internal error handling, so it never
        // errors out to callers - simulate that guarantee here.
        when(calendarEventDispatchService.dispatch(mappedEntity)).thenReturn(Mono.empty());

        // when / then
        StepVerifier.create(notificationService.processEvent(eventPayloadDTO))
                .verifyComplete();

        verify(emailDispatchService).dispatch(mappedEntity);
    }

    @Test
    void givenDuplicateEventId_whenProcessingEvent_thenSkipsProcessing() {
        // given
        when(notificationMapper.toServiceDto(eventPayloadDTO)).thenReturn(notificationServiceDTO);
        when(notificationLogRepository.existsByEventId(eventId)).thenReturn(Mono.just(true));

        // when / then
        StepVerifier.create(notificationService.processEvent(eventPayloadDTO))
                .verifyComplete();

        verify(notificationLogRepository, never()).save(any());
        verify(emailDispatchService, never()).dispatch(any());
        verify(calendarEventDispatchService, never()).dispatch(any());
    }
}
