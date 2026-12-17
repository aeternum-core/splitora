package com.splitora.controller;

import com.splitora.dto.NotificationDtos.NotificationsOverviewResponse;
import com.splitora.security.SecurityUtils;
import com.splitora.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final SecurityUtils securityUtils;

    public NotificationController(NotificationService notificationService, SecurityUtils securityUtils) {
        this.notificationService = notificationService;
        this.securityUtils = securityUtils;
    }

    @GetMapping
    public ResponseEntity<NotificationsOverviewResponse> getNotifications() {
        return ResponseEntity.ok(notificationService.getNotifications(securityUtils.getCurrentUserId()));
    }

    @PostMapping("/{notificationId}/read")
    public ResponseEntity<Map<String, String>> markRead(@PathVariable Long notificationId) {
        notificationService.markAsRead(securityUtils.getCurrentUserId(), notificationId);
        return ResponseEntity.ok(Map.of("message", "Notification marked as read."));
    }

    @PostMapping("/read-all")
    public ResponseEntity<Map<String, String>> markAllRead() {
        notificationService.markAllAsRead(securityUtils.getCurrentUserId());
        return ResponseEntity.ok(Map.of("message", "All notifications marked as read."));
    }
}
