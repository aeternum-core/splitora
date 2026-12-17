package com.splitora.service;

import com.splitora.dto.NotificationDtos.NotificationResponse;
import com.splitora.dto.NotificationDtos.NotificationsOverviewResponse;
import com.splitora.entity.Notification;
import com.splitora.entity.User;
import com.splitora.entity.enums.NotificationType;
import com.splitora.exception.ResourceNotFoundException;
import com.splitora.exception.UnauthorizedAccessException;
import com.splitora.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public void createNotification(
            User user,
            String title,
            String message,
            NotificationType type,
            Long referenceId
    ) {
        notificationRepository.save(new Notification(user, title, message, type, referenceId));
    }

    @Transactional(readOnly = true)
    public NotificationsOverviewResponse getNotifications(Long userId) {
        long unread = notificationRepository.countByUserIdAndReadFalse(userId);
        List<NotificationResponse> items = notificationRepository.findTop30ByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(n -> new NotificationResponse(
                        n.getId(),
                        n.getTitle(),
                        n.getMessage(),
                        n.getType(),
                        n.isRead(),
                        n.getReferenceId(),
                        n.getCreatedAt()
                ))
                .toList();
        return new NotificationsOverviewResponse(unread, items);
    }

    @Transactional
    public void markAsRead(Long userId, Long notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found."));
        if (!notification.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Cannot modify another user's notification.");
        }
        notification.markRead();
        notificationRepository.save(notification);
    }

    @Transactional
    public void markAllAsRead(Long userId) {
        List<Notification> unread = notificationRepository.findTop30ByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .filter(n -> !n.isRead())
                .toList();
        unread.forEach(Notification::markRead);
        notificationRepository.saveAll(unread);
    }
}
