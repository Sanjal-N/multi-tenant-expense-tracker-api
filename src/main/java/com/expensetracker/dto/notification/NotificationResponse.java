package com.expensetracker.dto.notification;

import com.expensetracker.entity.Notification;
import com.expensetracker.entity.NotificationType;

import java.time.Instant;
import java.time.LocalDate;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String message,
        Long subscriptionId,
        String subscriptionName,
        LocalDate dueDate,
        boolean read,
        Instant createdAt
) {
    public static NotificationResponse from(Notification n) {
        var sub = n.getSubscription();
        return new NotificationResponse(n.getId(), n.getType(), n.getMessage(),
                sub != null ? sub.getId() : null,
                sub != null ? sub.getName() : null,
                n.getDueDate(), n.isRead(), n.getCreatedAt());
    }
}
