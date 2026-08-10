package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.config.MailSecretsConfig.MailSenderProperties;
import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.data.entity.NotificationStatus;
import com.bycrafter.notificationmanager.data.repository.NotificationLogRepository;
import com.bycrafter.notificationmanager.service.factory.EmailTemplateServiceFactory;
import com.bycrafter.notificationmanager.util.EmailTemplateRenderer;
import com.bycrafter.notificationmanager.util.NotificationBodyConverter;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailDispatchServiceImplTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
            .withConfiguration(GreenMailConfiguration.aConfig().withUser("notifier@bycrafter.com", "secret"));

    @Mock
    private NotificationLogRepository notificationLogRepository;

    private EmailDispatchServiceImpl emailDispatchService;

    @BeforeEach
    void setUp() {
        JavaMailSenderImpl javaMailSender = new JavaMailSenderImpl();
        javaMailSender.setHost("localhost");
        javaMailSender.setPort(greenMail.getSmtp().getPort());
        javaMailSender.setUsername("notifier@bycrafter.com");
        javaMailSender.setPassword("secret");

        MailSenderProperties mailSenderProperties = new MailSenderProperties("notifier@bycrafter.com");

        EmailTemplateRenderer emailTemplateRenderer = new EmailTemplateRenderer();
        NotificationBodyConverter notificationBodyConverter = new NotificationBodyConverter(new tools.jackson.databind.ObjectMapper());
        DefaultEmailTemplateServiceImpl defaultEmailTemplateService = new DefaultEmailTemplateServiceImpl(emailTemplateRenderer);
        EmailTemplateServiceFactory emailTemplateServiceFactory = new EmailTemplateServiceFactory(
                List.of(
                        new UserAccountEmailTemplateServiceImpl(emailTemplateRenderer, notificationBodyConverter),
                        new ConferenceEmailTemplateServiceImpl(emailTemplateRenderer, notificationBodyConverter),
                        new SlotRequestEmailTemplateServiceImpl(emailTemplateRenderer, notificationBodyConverter,
                                "http://localhost:5173/slot-requests/action?token={token}"),
                        defaultEmailTemplateService),
                defaultEmailTemplateService);

        emailDispatchService = new EmailDispatchServiceImpl(javaMailSender, mailSenderProperties, notificationLogRepository,
                emailTemplateServiceFactory);
    }

    @Test
    void givenPendingNotificationLog_whenDispatch_thenSendsEmailAndMarksSuccess() throws jakarta.mail.MessagingException, java.io.IOException {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference Created")
                .body("{\"conferenceId\":\"c-1\"}")
                .status(NotificationStatus.PENDING)
                .build();
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(emailDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(greenMail.getReceivedMessages()).hasSize(1);
        assertThat(greenMail.getReceivedMessages()[0].getSubject()).isEqualTo("Conference Created");
        assertThat(greenMail.getReceivedMessages()[0].getContentType()).contains("text/html");
        String htmlContent = (String) greenMail.getReceivedMessages()[0].getContent();
        assertThat(htmlContent).contains("Conference Created").contains("conferenceId");
        assertThat(notificationLog.getStatus()).isEqualTo(NotificationStatus.SUCCESS);
        verify(notificationLogRepository).save(notificationLog);
    }

    @Test
    void givenUserCreatedEvent_whenDispatch_thenSendsWelcomeEmailWithRawPasswordAndLoginLink() throws jakarta.mail.MessagingException, java.io.IOException {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType("USER_CREATED")
                .recipientEmails(List.of("newuser@bycrafter.com"))
                .subject("Welcome to ByCrafter")
                .body("{\"username\":\"alice\",\"rawPassword\":\"Sup3r$ecret1\",\"loginUrl\":\"http://localhost:5173/login\"}")
                .status(NotificationStatus.PENDING)
                .build();
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(emailDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(greenMail.getReceivedMessages()).hasSize(1);
        String htmlContent = (String) greenMail.getReceivedMessages()[0].getContent();
        assertThat(htmlContent)
                .contains("alice")
                .contains("Sup3r$ecret1")
                .contains("href=\"http://localhost:5173/login\"");
        assertThat(notificationLog.getStatus()).isEqualTo(NotificationStatus.SUCCESS);
    }

    @Test
    void givenConferenceCreatedEvent_whenDispatch_thenSendsFormattedDetailsWithoutRawJson() throws jakarta.mail.MessagingException, java.io.IOException {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType("CONFERENCE_CREATED")
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference Created")
                .body("{\"title\":\"One Team\",\"location\":\"Room 42\",\"startTime\":1786392000000,\"endTime\":1786395600000}")
                .status(NotificationStatus.PENDING)
                .build();
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(emailDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(greenMail.getReceivedMessages()).hasSize(1);
        String htmlContent = (String) greenMail.getReceivedMessages()[0].getContent();
        assertThat(htmlContent)
                .contains("One Team")
                .contains("Room 42")
                .doesNotContain("startTime")
                .doesNotContain("1786392000000");
        assertThat(notificationLog.getStatus()).isEqualTo(NotificationStatus.SUCCESS);
    }

    @Test
    void givenConferenceUpdatedEventWithoutLocation_whenDispatch_thenDisplaysOnlineFallback() throws jakarta.mail.MessagingException, java.io.IOException {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType("CONFERENCE_UPDATED")
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference Updated")
                .body("{\"title\":\"One Team\",\"startTime\":1786392000000,\"endTime\":1786395600000}")
                .status(NotificationStatus.PENDING)
                .build();
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(emailDispatchService.dispatch(notificationLog))
                .verifyComplete();

        String htmlContent = (String) greenMail.getReceivedMessages()[0].getContent();
        assertThat(htmlContent).contains("Online");
        assertThat(notificationLog.getStatus()).isEqualTo(NotificationStatus.SUCCESS);
    }

    @Test
    void givenConferenceCancelledEvent_whenDispatch_thenSendsCancellationNoticeWithFormattedDetailsAndNoRawJson()
            throws jakarta.mail.MessagingException, java.io.IOException {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType("CONFERENCE_CANCELLED")
                .recipientEmails(List.of("attendee@bycrafter.com"))
                .subject("Conference Cancelled")
                .body("{\"title\":\"One Team\",\"location\":\"Room 42\",\"startTime\":1786392000000,\"endTime\":1786395600000}")
                .status(NotificationStatus.PENDING)
                .build();
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(emailDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(greenMail.getReceivedMessages()).hasSize(1);
        String htmlContent = (String) greenMail.getReceivedMessages()[0].getContent();
        assertThat(htmlContent)
                .contains("One Team")
                .contains("Room 42")
                .contains("cancelled")
                .doesNotContain("startTime")
                .doesNotContain("1786392000000");
        assertThat(notificationLog.getStatus()).isEqualTo(NotificationStatus.SUCCESS);
    }

    @Test
    void givenSlotRequestCreatedEvent_whenDispatch_thenSendsFormattedDetailsWithActionLinkAndNoRawJson()
            throws jakarta.mail.MessagingException, java.io.IOException {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType("SLOT_REQUEST_CREATED")
                .recipientEmails(List.of("organizer@bycrafter.com"))
                .subject("New slot change request")
                .body("{\"requesterUsername\":\"proysis\",\"conferenceId\":\"d2fb041c-132b-4386-a9dc-6aeb01706d81\","
                        + "\"actionToken\":\"ohJy2NtbUKtt01tLuQXepknbkpXIXIvRaj6Sp9FnwFo\","
                        + "\"slotRequestId\":\"9049857d-efb1-4d7e-b327-4457f1cff26c\","
                        + "\"requestedStartTime\":1787166000000,\"justification\":\"asdqwad\","
                        + "\"requestedEndTime\":1787342400000}")
                .status(NotificationStatus.PENDING)
                .build();
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(emailDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(greenMail.getReceivedMessages()).hasSize(1);
        String htmlContent = (String) greenMail.getReceivedMessages()[0].getContent();
        assertThat(htmlContent)
                .contains("proysis")
                .contains("d2fb041c-132b-4386-a9dc-6aeb01706d81")
                .contains("asdqwad")
                .contains("href=\"http://localhost:5173/slot-requests/action?token=ohJy2NtbUKtt01tLuQXepknbkpXIXIvRaj6Sp9FnwFo\"")
                .doesNotContain("requestedStartTime")
                .doesNotContain("1787166000000");
        assertThat(notificationLog.getStatus()).isEqualTo(NotificationStatus.SUCCESS);
    }

    @Test
    void givenSlotRequestResolvedRejectedEvent_whenDispatch_thenSendsRejectionNoticeWithoutRawJson()
            throws jakarta.mail.MessagingException, java.io.IOException {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType("SLOT_REQUEST_RESOLVED")
                .recipientEmails(List.of("21blackandwhite@gmail.com"))
                .subject("Your slot change request has been resolved")
                .body("{\"slotRequestId\":\"243391dc-513a-482f-a2e2-77f40cac6a92\",\"status\":\"REJECTED\","
                        + "\"conferenceId\":\"d2fb041c-132b-4386-a9dc-6aeb01706d81\"}")
                .status(NotificationStatus.PENDING)
                .build();
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(emailDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(greenMail.getReceivedMessages()).hasSize(1);
        String htmlContent = (String) greenMail.getReceivedMessages()[0].getContent();
        assertThat(htmlContent)
                .contains("243391dc-513a-482f-a2e2-77f40cac6a92")
                .contains("d2fb041c-132b-4386-a9dc-6aeb01706d81")
                .contains("rejected")
                .doesNotContain("slotRequestId");
        assertThat(notificationLog.getStatus()).isEqualTo(NotificationStatus.SUCCESS);
    }

    @Test
    void givenSlotRequestResolvedApprovedEvent_whenDispatch_thenSendsApprovalNoticeWithoutRawJson()
            throws jakarta.mail.MessagingException, java.io.IOException {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .eventType("SLOT_REQUEST_RESOLVED")
                .recipientEmails(List.of("organizer@bycrafter.com"))
                .subject("Your slot change request has been resolved")
                .body("{\"slotRequestId\":\"9049857d-efb1-4d7e-b327-4457f1cff26c\",\"status\":\"APPROVED\","
                        + "\"conferenceId\":\"d2fb041c-132b-4386-a9dc-6aeb01706d81\"}")
                .status(NotificationStatus.PENDING)
                .build();
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(emailDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(greenMail.getReceivedMessages()).hasSize(1);
        String htmlContent = (String) greenMail.getReceivedMessages()[0].getContent();
        assertThat(htmlContent)
                .contains("9049857d-efb1-4d7e-b327-4457f1cff26c")
                .contains("d2fb041c-132b-4386-a9dc-6aeb01706d81")
                .contains("approved")
                .doesNotContain("slotRequestId");
        assertThat(notificationLog.getStatus()).isEqualTo(NotificationStatus.SUCCESS);
    }

    @Test
    void givenNoRecipients_whenDispatch_thenMarksFailedWithErrorMessage() {
        // given
        NotificationLog notificationLog = NotificationLog.builder()
                .eventId(UUID.randomUUID())
                .recipientEmails(List.of())
                .subject("Conference Created")
                .body("{}")
                .status(NotificationStatus.PENDING)
                .build();
        when(notificationLogRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // when / then
        StepVerifier.create(emailDispatchService.dispatch(notificationLog))
                .verifyComplete();

        assertThat(notificationLog.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(notificationLog.getErrorMessage()).isNotNull();
        verify(notificationLogRepository).save(notificationLog);
    }
}
