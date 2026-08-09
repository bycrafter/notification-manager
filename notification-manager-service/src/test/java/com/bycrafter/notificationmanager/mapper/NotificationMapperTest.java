package com.bycrafter.notificationmanager.mapper;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.data.entity.NotificationStatus;
import com.bycrafter.notificationmanager.service.dto.EventPayloadDTO;
import com.bycrafter.notificationmanager.service.dto.NotificationResponseDTO;
import com.bycrafter.notificationmanager.service.dto.NotificationServiceDTO;
import com.bycrafter.notificationmanager.util.NotificationBodyConverter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationMapperTest {

    private NotificationMapper notificationMapper;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = JsonMapper.builder().build();
        NotificationBodyConverter notificationBodyConverter = new NotificationBodyConverter(objectMapper);
        notificationMapper = new NotificationMapperImpl(notificationBodyConverter);
    }

    @Test
    void givenEventPayloadDto_whenToServiceDto_thenAllFieldsMapped() {
        // given
        UUID eventId = UUID.randomUUID();
        EventPayloadDTO eventPayloadDTO = new EventPayloadDTO(
                eventId, "CONFERENCE_CREATED",
                List.of("attendee@bycrafter.com"), "Conference Created", Map.of("conferenceId", "c-1"));

        // when
        NotificationServiceDTO serviceDto = notificationMapper.toServiceDto(eventPayloadDTO);

        // then
        assertThat(serviceDto.eventId()).isEqualTo(eventId);
        assertThat(serviceDto.eventType()).isEqualTo("CONFERENCE_CREATED");
        assertThat(serviceDto.recipientEmails()).containsExactly("attendee@bycrafter.com");
        assertThat(serviceDto.subject()).isEqualTo("Conference Created");
        assertThat(serviceDto.body()).containsEntry("conferenceId", "c-1");
    }

    @Test
    void givenServiceDto_whenToEntity_thenBodySerializedAsJsonAndLifecycleFieldsIgnored() {
        // given
        UUID eventId = UUID.randomUUID();
        NotificationServiceDTO serviceDto = new NotificationServiceDTO(
                eventId, "CONFERENCE_UPDATED",
                List.of("attendee@bycrafter.com"), "Conference Updated", Map.of("conferenceId", "c-2"));

        // when
        NotificationLog entity = notificationMapper.toEntity(serviceDto);

        // then
        assertThat(entity.getEventId()).isEqualTo(eventId);
        assertThat(entity.getBody()).contains("conferenceId").contains("c-2");
        assertThat(entity.getId()).isNull();
        assertThat(entity.getStatus()).isNull();
        assertThat(entity.getCreatedAt()).isNull();
        assertThat(entity.getUpdatedAt()).isNull();
    }

    @Test
    void givenNotificationLog_whenToResponseDto_thenAllFieldsMapped() {
        // given
        UUID eventId = UUID.randomUUID();
        NotificationLog entity = NotificationLog.builder()
                .id("id-1")
                .eventId(eventId)
                .eventType("CONFERENCE_CANCELLED")
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference Cancelled")
                .status(NotificationStatus.SUCCESS)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        // when
        NotificationResponseDTO responseDto = notificationMapper.toResponseDto(entity);

        // then
        assertThat(responseDto.id()).isEqualTo("id-1");
        assertThat(responseDto.eventId()).isEqualTo(eventId);
        assertThat(responseDto.status()).isEqualTo(NotificationStatus.SUCCESS);
    }
}
