package com.nutrition.controller;

import com.nutrition.dto.NotificationDto;
import com.nutrition.dto.PageResponse;
import com.nutrition.security.CustomUserDetails;
import com.nutrition.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Notification Management Controller.
Handles in-app notification retrieval, unread counts, and batch mark-read operations.
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * Handles request to get my notifications.
     */
    @GetMapping("/me")
    public ResponseEntity<?> getMyNotifications(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        Long userId = userDetails != null ? userDetails.getId() : null;
        com.nutrition.entity.Role role = userDetails != null ? userDetails.getRole() : null;
        List<NotificationDto> items = notificationService.getNotificationsForUser(userId, role);
        if (page != null || size != null) {
            return ResponseEntity.ok(PageResponse.slice(
                    items, page != null ? page : 0, size != null ? size : 20));
        }
        return ResponseEntity.ok(items);
    }

    /**
     * Handles request to send notification.
     */
    @PostMapping("/send")
    public ResponseEntity<NotificationDto> sendNotification(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestBody NotificationDto dto) {
        // Sender always comes from the authenticated session, never from the request body
        Long senderId = userDetails != null ? userDetails.getId() : null;
        return ResponseEntity.ok(notificationService.sendNotification(dto, senderId));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<java.util.Map<String, Long>> unreadCount(@AuthenticationPrincipal CustomUserDetails userDetails) {
        Long userId = userDetails != null ? userDetails.getId() : null;
        return ResponseEntity.ok(java.util.Map.of("total", notificationService.getUnreadCount(userId)));
    }

    /**
     * Handles request to mark as read.
     */
    @PutMapping("/{id}/read")
    public ResponseEntity<Void> markAsRead(@AuthenticationPrincipal CustomUserDetails userDetails, @PathVariable Long id) {
        notificationService.markAsRead(id, userDetails.getId());
        return ResponseEntity.ok().build();
    }

    /**
     * Handles request to mark all as read.
     */
    @PutMapping("/read-all")
    public ResponseEntity<Void> markAllAsRead(@AuthenticationPrincipal CustomUserDetails userDetails) {
        Long userId = userDetails != null ? userDetails.getId() : null;
        notificationService.markAllAsReadForUser(userId);
        return ResponseEntity.ok().build();
    }

    /**
     * Handles request to delete notification.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteNotification(@AuthenticationPrincipal CustomUserDetails userDetails, @PathVariable Long id) {
        notificationService.deleteNotification(id, userDetails.getId());
        return ResponseEntity.ok().build();
    }

    /**
     * Handles request to clear all notifications.
     */
    @DeleteMapping("/clear-all")
    public ResponseEntity<Void> clearAllNotifications(@AuthenticationPrincipal CustomUserDetails userDetails) {
        Long userId = userDetails != null ? userDetails.getId() : null;
        if (userId != null) {
            notificationService.deleteAllNotificationsForUser(userId);
        }
        return ResponseEntity.ok().build();
    }
}
