package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.data.entity.NotificationStatus;
import com.bycrafter.notificationmanager.util.EmailTemplateRenderer;
import com.bycrafter.notificationmanager.util.NotificationBodyConverter;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ConferenceEmailTemplateServiceImplTest {

    private final ConferenceEmailTemplateServiceImpl conferenceEmailTemplateService =
            new ConferenceEmailTemplateServiceImpl(new EmailTemplateRenderer(), new NotificationBodyConverter(new ObjectMapper()));

    @Test
    void givenConferenceCreatedEventWithJoinLink_whenBuildHtmlEmail_thenIncludesJoinLinkRow() {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType("CONFERENCE_CREATED")
                .subject("Conference Created")
                .body("{\"title\":\"One Team\",\"location\":\"Room 42\",\"startTime\":1786392000000,\"endTime\":1786395600000,"
                        + "\"virtualProviderJoinLink\":\"https://meet.google.com/abc-defg-hij\"}")
                .status(NotificationStatus.PENDING)
                .build();

        // when
        String htmlEmail = conferenceEmailTemplateService.buildHtmlEmail(notificationLog);

        // then
        assertThat(htmlEmail)
                .contains("Join Link")
                .contains("href=\"https://meet.google.com/abc-defg-hij\"");
    }

    @Test
    void givenConferenceUpdatedEventWithJoinLink_whenBuildHtmlEmail_thenIncludesJoinLinkRow() {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType("CONFERENCE_UPDATED")
                .subject("Conference Updated")
                .body("{\"title\":\"One Team\",\"location\":\"Room 42\",\"startTime\":1786392000000,\"endTime\":1786395600000,"
                        + "\"virtualProviderJoinLink\":\"https://meet.google.com/abc-defg-hij\"}")
                .status(NotificationStatus.PENDING)
                .build();

        // when
        String htmlEmail = conferenceEmailTemplateService.buildHtmlEmail(notificationLog);

        // then
        assertThat(htmlEmail)
                .contains("Join Link")
                .contains("href=\"https://meet.google.com/abc-defg-hij\"");
    }

    @Test
    void givenConferenceCreatedEventWithoutJoinLink_whenBuildHtmlEmail_thenOmitsJoinLinkRow() {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType("CONFERENCE_CREATED")
                .subject("Conference Created")
                .body("{\"title\":\"One Team\",\"location\":\"Room 42\",\"startTime\":1786392000000,\"endTime\":1786395600000}")
                .status(NotificationStatus.PENDING)
                .build();

        // when
        String htmlEmail = conferenceEmailTemplateService.buildHtmlEmail(notificationLog);

        // then
        assertThat(htmlEmail).doesNotContain("Join Link");
    }

    @Test
    void givenConferenceCancelledEventWithJoinLinkInBody_whenBuildHtmlEmail_thenOmitsJoinLinkRow() {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType("CONFERENCE_CANCELLED")
                .subject("Conference Cancelled")
                .body("{\"title\":\"One Team\",\"location\":\"Room 42\",\"startTime\":1786392000000,\"endTime\":1786395600000,"
                        + "\"virtualProviderJoinLink\":\"https://meet.google.com/abc-defg-hij\"}")
                .status(NotificationStatus.PENDING)
                .build();

        // when
        String htmlEmail = conferenceEmailTemplateService.buildHtmlEmail(notificationLog);

        // then
        assertThat(htmlEmail)
                .contains("cancelled")
                .doesNotContain("Join Link")
                .doesNotContain("https://meet.google.com/abc-defg-hij");
    }
}
