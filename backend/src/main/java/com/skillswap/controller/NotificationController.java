package com.skillswap.controller;

import com.skillswap.model.Notification;
import com.skillswap.repository.NotificationRepository;
import com.skillswap.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationRepository notifications;
    private final UserRepository users;

    public NotificationController(NotificationRepository notifications, UserRepository users) {
        this.notifications = notifications;
        this.users = users;
    }

    @GetMapping
    public List<Notification> mine(Authentication auth) {
        Long userId = users.findByEmail(auth.getName()).orElseThrow().getId();
        return notifications.findByRecipientIdOrderByCreatedAtDesc(userId);
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<?> markRead(@PathVariable Long id, Authentication auth) {
        Notification notification = notifications.findById(id).orElse(null);
        if (notification == null) return ResponseEntity.notFound().build();
        if (!notification.getRecipient().getEmail().equals(auth.getName()))
            return ResponseEntity.status(403).build();
        notification.setRead(true);
        return ResponseEntity.ok(notifications.save(notification));
    }
}
