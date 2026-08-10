package com.bycrafter.notificationmanager.service.impl;

import com.bycrafter.notificationmanager.config.MailSecretsConfig.MailSenderProperties;
import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.data.entity.NotificationStatus;
import com.bycrafter.notificationmanager.data.repository.NotificationLogRepository;
import com.bycrafter.notificationmanager.service.contract.EmailDispatchService;
import com.bycrafter.notificationmanager.service.factory.EmailTemplateServiceFactory;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailDispatchServiceImpl implements EmailDispatchService {

    private final JavaMailSender javaMailSender;
    private final MailSenderProperties mailSenderProperties;
    private final NotificationLogRepository notificationLogRepository;
    private final EmailTemplateServiceFactory emailTemplateServiceFactory;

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

            String htmlContent = emailTemplateServiceFactory.resolve(notificationLog.getEventType())
                    .buildHtmlEmail(notificationLog);
            helper.setText(htmlContent, true);

            javaMailSender.send(mimeMessage);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to build notification email", e);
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
