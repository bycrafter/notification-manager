package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.data.entity.NotificationStatus;
import com.bycrafter.notificationmanager.data.repository.NotificationLogRepository;
import com.bycrafter.notificationmanager.service.contract.GoogleCalendarService;
import com.bycrafter.notificationmanager.util.NotificationBodyConverter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CalendarEventDispatchServiceImplTest {

    @Mock
    private GoogleCalendarService googleCalendarService;

    @Mock
    private NotificationLogRepository notificationLogRepository;

    private CalendarEventDispatchServiceImpl calendarEventDispatchService;

    @BeforeEach
    void setUp() {
        calendarEventDispatchService = new CalendarEventDispatchServiceImpl(
                googleCalendarService, notificationLogRepository, new NotificationBodyConverter(new ObjectMapper()));
    }

    @Test
    void givenConferenceCreatedEvent_whenDispatch_thenCreatesCalendarEventAndPersistsProviderEventId() {
        // given
        NotificationLog notificationLog = conferenceLog("CONFERENCE_CREATED", null);
        when(googleCalendarService.createCalendarEvent(eq(notificationLog), anyMap())).thenReturn(Mono.just("g-event-1"));
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(notificationLog.getProviderEventId()).isEqualTo("g-event-1");
        verify(notificationLogRepository).save(notificationLog);
        verify(googleCalendarService, never()).updateCalendarEvent(any(), any(), anyMap());
    }

    @Test
    void givenConferenceCreatedEventWithMeetProviderEventIdAlreadyProvisioned_whenDispatch_thenSkipsCalendarCreateAndPersistsIncomingId() {
        // given: conference-manager already created the calendar event while provisioning the
        // Google Meet join link, so the event body already carries a providerEventId for MEET.
        NotificationLog notificationLog = conferenceLog("CONFERENCE_CREATED", null,
                "{\"title\":\"One Team\",\"location\":\"Room 42\",\"startTime\":1786392000000,\"endTime\":1786395600000,"
                        + "\"providerEventId\":\"meet-event-1\",\"providerVendor\":\"MEET\"}");
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(notificationLog.getProviderEventId()).isEqualTo("meet-event-1");
        verify(notificationLogRepository).save(notificationLog);
        verify(googleCalendarService, never()).createCalendarEvent(any(), anyMap());
        verify(googleCalendarService, never()).updateCalendarEvent(any(), any(), anyMap());
    }

    @Test
    void givenConferenceCreatedEventWithProviderEventIdButNonMeetVendor_whenDispatch_thenStillCreatesCalendarEvent() {
        // given: a providerEventId is present but for a different vendor than MEET, so the
        // calendar event still needs to be created by notification-manager itself.
        NotificationLog notificationLog = conferenceLog("CONFERENCE_CREATED", null,
                "{\"title\":\"One Team\",\"location\":\"Room 42\",\"startTime\":1786392000000,\"endTime\":1786395600000,"
                        + "\"providerEventId\":\"zoom-account-1\",\"providerVendor\":\"ZOOM\"}");
        when(googleCalendarService.createCalendarEvent(eq(notificationLog), anyMap())).thenReturn(Mono.just("g-event-1"));
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(notificationLog.getProviderEventId()).isEqualTo("g-event-1");
        verify(googleCalendarService).createCalendarEvent(eq(notificationLog), anyMap());
    }

    @Test
    void givenConferenceUpdatedEventWithExistingProviderEventId_whenDispatch_thenUpdatesExistingCalendarEvent() {
        // given
        NotificationLog notificationLog = conferenceLog("CONFERENCE_UPDATED", "g-event-existing");
        when(googleCalendarService.updateCalendarEvent(eq("g-event-existing"), eq(notificationLog), anyMap()))
                .thenReturn(Mono.just("g-event-existing"));
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(notificationLog.getProviderEventId()).isEqualTo("g-event-existing");
        verify(googleCalendarService, never()).createCalendarEvent(any(), anyMap());
    }

    @Test
    void givenConferenceUpdatedEventWithoutProviderEventId_whenDispatch_thenFallsBackToCreatingCalendarEvent() {
        // given
        NotificationLog notificationLog = conferenceLog("CONFERENCE_UPDATED", null);
        when(googleCalendarService.createCalendarEvent(eq(notificationLog), anyMap())).thenReturn(Mono.just("g-event-new"));
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(notificationLog.getProviderEventId()).isEqualTo("g-event-new");
        verify(googleCalendarService, never()).updateCalendarEvent(any(), any(), anyMap());
    }

    @Test
    void givenConferenceCancelledEventWithExistingProviderEventId_whenDispatch_thenCancelsCalendarEvent() {
        // given
        NotificationLog notificationLog = conferenceLog("CONFERENCE_CANCELLED", "g-event-existing");
        when(googleCalendarService.cancelCalendarEvent("g-event-existing")).thenReturn(Mono.empty());

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        verify(googleCalendarService).cancelCalendarEvent("g-event-existing");
        verify(notificationLogRepository, never()).save(any());
    }

    @Test
    void givenConferenceCancelledEventWithoutProviderEventId_whenDispatch_thenSkipsCalendarCancellation() {
        // given
        NotificationLog notificationLog = conferenceLog("CONFERENCE_CANCELLED", null);

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        verify(googleCalendarService, never()).cancelCalendarEvent(any());
    }

    @Test
    void givenConferenceUpdatedEventWithoutProviderEventIdButKnownConferenceId_whenDispatch_thenUpdatesEventFoundByConferenceId() {
        // given
        NotificationLog notificationLog = conferenceLog("CONFERENCE_UPDATED", null);
        notificationLog.setConferenceId("conf-1");
        NotificationLog priorLog = conferenceLog("CONFERENCE_CREATED", "g-event-prior");
        when(notificationLogRepository.findFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNullOrderByCreatedAtDesc(
                        "conf-1", "CONFERENCE_CREATED", NotificationStatus.SUCCESS))
                .thenReturn(Mono.just(priorLog));
        when(googleCalendarService.updateCalendarEvent(eq("g-event-prior"), eq(notificationLog), anyMap()))
                .thenReturn(Mono.just("g-event-prior"));
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(notificationLog.getProviderEventId()).isEqualTo("g-event-prior");
        verify(googleCalendarService, never()).createCalendarEvent(any(), anyMap());
    }

    @Test
    void givenConferenceUpdatedEventWithUnknownConferenceId_whenDispatch_thenFallsBackToCreatingCalendarEvent() {
        // given
        NotificationLog notificationLog = conferenceLog("CONFERENCE_UPDATED", null);
        notificationLog.setConferenceId("conf-unknown");
        when(notificationLogRepository.findFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNullOrderByCreatedAtDesc(
                        "conf-unknown", "CONFERENCE_CREATED", NotificationStatus.SUCCESS))
                .thenReturn(Mono.empty());
        when(googleCalendarService.createCalendarEvent(eq(notificationLog), anyMap())).thenReturn(Mono.just("g-event-new"));
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(notificationLog.getProviderEventId()).isEqualTo("g-event-new");
        verify(googleCalendarService, never()).updateCalendarEvent(any(), any(), anyMap());
    }

    @Test
    void givenConferenceCancelledEventWithoutProviderEventIdButKnownConferenceId_whenDispatch_thenCancelsEventFoundByConferenceId() {
        // given
        NotificationLog notificationLog = conferenceLog("CONFERENCE_CANCELLED", null);
        notificationLog.setConferenceId("conf-1");
        NotificationLog priorLog = conferenceLog("CONFERENCE_CREATED", "g-event-prior");
        when(notificationLogRepository.findFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNullOrderByCreatedAtDesc(
                        "conf-1", "CONFERENCE_CREATED", NotificationStatus.SUCCESS))
                .thenReturn(Mono.just(priorLog));
        when(googleCalendarService.cancelCalendarEvent("g-event-prior")).thenReturn(Mono.empty());

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        verify(googleCalendarService).cancelCalendarEvent("g-event-prior");
    }

    @Test
    void givenConferenceCancelledEventWithUnknownConferenceId_whenDispatch_thenSkipsCalendarCancellation() {
        // given
        NotificationLog notificationLog = conferenceLog("CONFERENCE_CANCELLED", null);
        notificationLog.setConferenceId("conf-unknown");
        when(notificationLogRepository.findFirstByConferenceIdAndEventTypeAndStatusAndProviderEventIdNotNullOrderByCreatedAtDesc(
                        "conf-unknown", "CONFERENCE_CREATED", NotificationStatus.SUCCESS))
                .thenReturn(Mono.empty());

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        verify(googleCalendarService, never()).cancelCalendarEvent(any());
    }

    @Test
    void givenUnsupportedEventType_whenDispatch_thenSkipsCalendarOperationEntirely() {
        // given
        NotificationLog notificationLog = conferenceLog("USER_CREATED", null);

        // when / then
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        verify(googleCalendarService, never()).createCalendarEvent(any(), anyMap());
        verify(googleCalendarService, never()).updateCalendarEvent(any(), any(), anyMap());
        verify(googleCalendarService, never()).cancelCalendarEvent(any());
    }

    @Test
    void givenGoogleCalendarApiFailure_whenDispatch_thenSwallowsErrorAndCompletesWithoutPropagating() {
        // given
        NotificationLog notificationLog = conferenceLog("CONFERENCE_CREATED", null);
        when(googleCalendarService.createCalendarEvent(eq(notificationLog), anyMap()))
                .thenReturn(Mono.error(new RuntimeException("Google Calendar API quota exceeded")));

        // when / then - dispatch() MUST NOT propagate the failure to the caller
        StepVerifier.create(calendarEventDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(notificationLog.getProviderEventId()).isNull();
    }

    private NotificationLog conferenceLog(String eventType, String providerEventId) {
        return conferenceLog(eventType, providerEventId,
                "{\"title\":\"One Team\",\"location\":\"Room 42\",\"startTime\":1786392000000,\"endTime\":1786395600000}");
    }

    private NotificationLog conferenceLog(String eventType, String providerEventId, String body) {
        return NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType(eventType)
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference notice")
                .body(body)
                .providerEventId(providerEventId)
                .build();
    }
}
