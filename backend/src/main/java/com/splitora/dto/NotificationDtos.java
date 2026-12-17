package com.splitora.dto;

import com.splitora.entity.enums.NotificationType;

import java.time.Instant;
import java.util.List;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationResponse(
            Long id,
            String title,
            String message,
            NotificationType type,
            boolean read,
            Long referenceId,
            Instant createdAt
    ) {
    }

    public record NotificationsOverviewResponse(
            long unreadCount,
            List<NotificationResponse> notifications
    ) {
    }
}
