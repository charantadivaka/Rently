package com.rently.service;

import com.rently.dto.notification.EmailNotificationEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Delivers plain-text notification emails asynchronously only after the originating transaction commits.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String fromEmail;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onEmailNotification(EmailNotificationEvent event) {
        if (event == null || event.to() == null || event.to().isBlank()) {
            return;
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            if (fromEmail != null && !fromEmail.isBlank()) {
                msg.setFrom(fromEmail);
            }
            msg.setTo(event.to());
            msg.setSubject(event.subject());
            msg.setText(event.body());
            mailSender.send(msg);
        } catch (Exception ex) {
            log.error("Failed to send email to {}: {}", event.to(), ex.getMessage());
        }
    }
}
