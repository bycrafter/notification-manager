package com.bycrafter.notificationmanager.consumer;

import com.bycrafter.notificationmanager.service.contract.NotificationService;
import com.bycrafter.notificationmanager.service.dto.EventPayloadDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationEventConsumerTest {

    @Mock
    private NotificationService notificationService;

    private NotificationEventConsumer notificationEventConsumer;

    @Test
    void givenValidEventPayload_whenOnMessage_thenDelegatesToNotificationService() {
        // given
        ObjectMapper objectMapper = JsonMapper.builder().build();
        notificationEventConsumer = new NotificationEventConsumer(notificationService, objectMapper);
        when(notificationService.processEvent(any())).thenReturn(Mono.empty());
        String payload = """
                {
                  "eventId": "11111111-1111-1111-1111-111111111111",
                  "eventType": "CONFERENCE_CREATED",
                  "recipientEmails": ["attendee@bycrafter.com"],
                  "subject": "Conference Created",
                  "body": {"conferenceId": "c-1"}
                }
                """;

        // when
        notificationEventConsumer.onMessage(payload);

        // then
        ArgumentCaptor<EventPayloadDTO> captor = ArgumentCaptor.forClass(EventPayloadDTO.class);
        verify(notificationService).processEvent(captor.capture());
        assertThat(captor.getValue().eventId()).isEqualTo(UUID.fromString("11111111-1111-1111-1111-111111111111"));
        assertThat(captor.getValue().eventType()).isEqualTo("CONFERENCE_CREATED");
    }

    @Test
    void givenMalformedPayload_whenOnMessage_thenDoesNotThrowAndSkipsProcessing() {
        // given
        ObjectMapper objectMapper = JsonMapper.builder().build();
        notificationEventConsumer = new NotificationEventConsumer(notificationService, objectMapper);
        String malformedPayload = "{ not-json ";

        // when / then
        notificationEventConsumer.onMessage(malformedPayload);
        verify(notificationService, never()).processEvent(any());
    }
}
