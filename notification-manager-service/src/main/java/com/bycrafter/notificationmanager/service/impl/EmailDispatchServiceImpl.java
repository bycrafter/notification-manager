package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.config.MailSecretsConfig.MailSenderProperties;
import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.data.entity.NotificationStatus;
import com.bycrafter.notificationmanager.data.repository.NotificationLogRepository;
import com.bycrafter.notificationmanager.service.contract.EmailDispatchService;
import com.bycrafter.notificationmanager.util.EmailTemplateService;
import com.bycrafter.notificationmanager.util.NotificationBodyConverter;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailDispatchServiceImpl implements EmailDispatchService {

    private static final String USER_CREATED_EVENT_TYPE = "USER_CREATED";
    private static final String CONFERENCE_CREATED_EVENT_TYPE = "CONFERENCE_CREATED";
    private static final String CONFERENCE_UPDATED_EVENT_TYPE = "CONFERENCE_UPDATED";
    private static final String CONFERENCE_CANCELLED_EVENT_TYPE = "CONFERENCE_CANCELLED";
    private static final Set<String> CONFERENCE_EVENT_TYPES = Set.of(
            CONFERENCE_CREATED_EVENT_TYPE, CONFERENCE_UPDATED_EVENT_TYPE, CONFERENCE_CANCELLED_EVENT_TYPE);

    private final JavaMailSender javaMailSender;
    private final MailSenderProperties mailSenderProperties;
    private final NotificationLogRepository notificationLogRepository;
    private final EmailTemplateService emailTemplateService;
    private final NotificationBodyConverter notificationBodyConverter;

    @Override
    public Mono<Void> dispatch(NotificationLog notificationLog) {
        return Mono.<Void>fromRunnable(() -> sendMail(notificationLog))
                .subscribeOn(Schedulers.boundedElastic())
                .then(Mono.defer(() -> markSuccess(notificationLog)))
                .onErrorResume(e -> {
                    log.error("Failed to dispatch notification email. eventId={}", notificationLog.getEventId(), e);
                    return markFailed(notificationLog, e);
                });
    }

    private void sendMail(NotificationLog notificationLog) {
        try {
            MimeMessage mimeMessage = javaMailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, false, "UTF-8");
            helper.setFrom(mailSenderProperties.getFromAddress());
            helper.setTo(notificationLog.getRecipientEmails().toArray(new String[0]));
            helper.setSubject(notificationLog.getSubject());

            String htmlContent = buildHtmlContent(notificationLog);
            helper.setText(htmlContent, true);

            javaMailSender.send(mimeMessage);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to build notification email", e);
        }
    }

    private String buildHtmlContent(NotificationLog notificationLog) {
        String eventType = notificationLog.getEventType();
        if (USER_CREATED_EVENT_TYPE.equals(eventType)) {
            Map<String, Object> body = notificationBodyConverter.toMap(notificationLog.getBody());
            String username = stringValue(body.get("username"));
            String rawPassword = stringValue(body.get("rawPassword"));
            String loginUrl = stringValue(body.get("loginUrl"));
            String welcomeBody = emailTemplateService.buildAccountCreatedBody(username, rawPassword, loginUrl);
            return emailTemplateService.renderWithHtmlBody(
                    notificationLog.getSubject(),
                    eventType,
                    welcomeBody);
        }
        if (eventType != null && CONFERENCE_EVENT_TYPES.contains(eventType)) {
            Map<String, Object> body = notificationBodyConverter.toMap(notificationLog.getBody());
            String title = stringValue(body.get("title"));
            String location = stringValue(body.get("location"));
            Long startTime = longValue(body.get("startTime"));
            Long endTime = longValue(body.get("endTime"));
            String conferenceBody = CONFERENCE_CANCELLED_EVENT_TYPE.equals(eventType)
                    ? emailTemplateService.buildConferenceCancelledBody(title, location, startTime, endTime)
                    : emailTemplateService.buildConferenceEventBody(title, location, startTime, endTime);
            return emailTemplateService.renderWithHtmlBody(
                    notificationLog.getSubject(),
                    eventType,
                    conferenceBody);
        }
        return emailTemplateService.render(
                notificationLog.getSubject(),
                eventType,
                notificationLog.getBody());
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long longValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            log.warn("Unable to parse timestamp value: {}", value);
            return null;
        }
    }

    private Mono<Void> markSuccess(NotificationLog notificationLog) {
        notificationLog.setStatus(NotificationStatus.SUCCESS);
        notificationLog.setUpdatedAt(LocalDateTime.now());
        return notificationLogRepository.save(notificationLog).then();
    }

    private Mono<Void> markFailed(NotificationLog notificationLog, Throwable e) {
        notificationLog.setStatus(NotificationStatus.FAILED);
        notificationLog.setErrorMessage(e.getMessage());
        notificationLog.setUpdatedAt(LocalDateTime.now());
        return notificationLogRepository.save(notificationLog).then();
    }
}
