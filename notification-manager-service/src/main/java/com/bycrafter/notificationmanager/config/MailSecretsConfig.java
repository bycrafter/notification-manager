package com.bycrafter.notificationmanager.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Properties;

/**
 * Builds the {@link JavaMailSender} bean programmatically from SMTP credentials
 * dynamically fetched from AWS Secrets Manager (secret: notification-manager/smtp-credentials).
 * <p>
 * NOTE: {@code application.yml} MUST NOT contain any {@code spring.mail.*} properties.
 * The secret is imported via {@code spring.config.import: aws-secretsmanager:notification-manager/smtp-credentials}
 * and its keys ({@code mail_username}, {@code mail_password}, {@code mail_host}, {@code mail_port})
 * are resolved exclusively here.
 */
@Configuration
public class MailSecretsConfig {

    @Value("${mail.username}")
    private String username;

    @Value("${mail.password}")
    private String password;

    @Value("${mail.host}")
    private String host;

    @Value("${mail.port}")
    private int port;

    @Bean
    public JavaMailSender javaMailSender() {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost(host);
        mailSender.setPort(port);
        mailSender.setUsername(username);
        mailSender.setPassword(password);

        Properties props = mailSender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");

        return mailSender;
    }

    @Bean
    public MailSenderProperties mailSenderProperties() {
        return new MailSenderProperties(username);
    }

    @Getter
    public static class MailSenderProperties {
        private final String fromAddress;

        public MailSenderProperties(String fromAddress) {
            this.fromAddress = fromAddress;
        }
    }
}
