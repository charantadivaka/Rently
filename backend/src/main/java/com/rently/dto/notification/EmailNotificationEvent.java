package com.rently.dto.notification;

/**
 * Immutable email payload extracted inside an active transaction for post-commit async delivery.
 */
public record EmailNotificationEvent(String to, String subject, String body) {
}
