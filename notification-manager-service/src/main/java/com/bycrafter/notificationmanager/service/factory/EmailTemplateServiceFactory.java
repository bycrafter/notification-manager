package com.bycrafter.notificationmanager.service.factory;

import com.bycrafter.notificationmanager.event.NotificationEventType;
import com.bycrafter.notificationmanager.service.contract.EmailTemplateService;
import com.bycrafter.notificationmanager.service.impl.DefaultEmailTemplateServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Factory that resolves the {@link EmailTemplateService} strategy responsible for a
 * given {@code eventType}. Every non-default {@link EmailTemplateService} bean
 * self-registers via {@link EmailTemplateService#getSupportedEventTypes()}; unknown or
 * unregistered event types fall back to {@link DefaultEmailTemplateServiceImpl}.
 */
@Slf4j
@Component
public class EmailTemplateServiceFactory {

    private final Map<NotificationEventType, EmailTemplateService> emailTemplateServicesByEventType;
    private final EmailTemplateService defaultEmailTemplateService;

    public EmailTemplateServiceFactory(List<EmailTemplateService> emailTemplateServices,
                                        DefaultEmailTemplateServiceImpl defaultEmailTemplateService) {
        this.defaultEmailTemplateService = defaultEmailTemplateService;
        this.emailTemplateServicesByEventType = emailTemplateServices.stream()
                .filter(service -> service != defaultEmailTemplateService)
                .flatMap(service -> service.getSupportedEventTypes().stream()
                        .map(eventType -> Map.entry(eventType, service)))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * Resolves the {@link EmailTemplateService} for the given raw {@code eventType} code,
     * falling back to the default implementation when the code is null, unrecognized, or
     * has no dedicated implementation registered.
     */
    public EmailTemplateService resolve(String eventTypeCode) {
        NotificationEventType eventType = NotificationEventType.fromCode(eventTypeCode);
        EmailTemplateService emailTemplateService = emailTemplateServicesByEventType.get(eventType);
        if (emailTemplateService == null) {
            log.debug("No dedicated EmailTemplateService for eventType={}, using default", eventTypeCode);
            return defaultEmailTemplateService;
        }
        return emailTemplateService;
    }
}
