package com.klu.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.klu.entity.Notification;
import com.klu.service.NotificationService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    // Notification producers submit through the trusted ADMIN service role.
    @PostMapping
    public ResponseEntity<?> createNotification(
            @RequestBody Notification notification,
            @RequestHeader("X-User-Role") String requesterRole) {

        if (!"ADMIN".equalsIgnoreCase(requesterRole)) {
            return ResponseEntity.status(403)
                    .body("Only ADMIN or trusted services can create notifications.");
        }

        boolean hasRoleRecipient = notification.getRecipientRole() != null
                && !notification.getRecipientRole().isBlank();
        if ((notification.getUserId() == null) != hasRoleRecipient) {
            return ResponseEntity.badRequest()
                    .body("Provide exactly one notification recipient.");
        }
        if (hasRoleRecipient
                && !"ADMIN".equalsIgnoreCase(notification.getRecipientRole())) {
            return ResponseEntity.badRequest()
                    .body("Only ADMIN role notifications are supported.");
        }

        if (notification.getComplaintId() == null
                || notification.getMessage() == null
                || notification.getMessage().isBlank()
                || notification.getType() == null
                || notification.getType().isBlank()) {

            return ResponseEntity.badRequest()
                    .body("Complaint ID, Message and Type are required.");
        }

        if (hasRoleRecipient) notification.setRecipientRole("ADMIN");

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(notificationService.createNotification(notification));
    }

    // Get All Notifications - ADMIN only
    @GetMapping
    public ResponseEntity<?> getAllNotifications(
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("Access denied. ADMIN role required.");
        }

        return ResponseEntity.ok(
                notificationService.getAllNotifications());
    }

    // Get My Notifications
    @GetMapping("/my")
    public ResponseEntity<?> getMyNotifications(
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        return ResponseEntity.ok(
                notificationService.getNotificationsForRecipient(userId, role));
    }

    // Get Notification By ID
    @GetMapping("/{id}")
    public ResponseEntity<?> getNotificationById(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        Notification notification =
                notificationService.getNotificationById(id);

        if (notification == null) {
            return ResponseEntity.notFound().build();
        }

        if ("ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.ok(notification);
        }

        if (notification.getUserId() == null
                || !notification.getUserId().equals(userId)) {

            return ResponseEntity.status(403)
                    .body("Access denied. This notification does not belong to you.");
        }

        return ResponseEntity.ok(notification);
    }

    // Get Notifications By User - ADMIN only
    @GetMapping("/user/{userId}")
    public ResponseEntity<?> getNotificationsByUserId(
            @PathVariable Long userId,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("Access denied. ADMIN role required.");
        }

        return ResponseEntity.ok(
                notificationService.getNotificationsByUserId(userId));
    }

    // Get Notifications By Complaint - ADMIN only
    @GetMapping("/complaint/{complaintId}")
    public ResponseEntity<?> getNotificationsByComplaintId(
            @PathVariable Long complaintId,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("Access denied. ADMIN role required.");
        }

        return ResponseEntity.ok(
                notificationService.getNotificationsByComplaintId(
                        complaintId));
    }

    // Get My Unread Notifications
    @GetMapping("/my/unread")
    public ResponseEntity<?> getMyUnreadNotifications(
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        return ResponseEntity.ok(
                notificationService.getUnreadNotifications(userId, role));
    }

    // Mark Notification As Read
    @PutMapping("/{id}/read")
    public ResponseEntity<?> markAsRead(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        Notification notification =
                notificationService.getNotificationById(id);

        if (notification == null) {
            return ResponseEntity.notFound().build();
        }

        boolean isAdminRoleNotification = "ADMIN".equalsIgnoreCase(role)
                && "ADMIN".equalsIgnoreCase(notification.getRecipientRole());
        boolean isPersonalNotification = notification.getUserId() != null
                && notification.getUserId().equals(userId);
        if (!isAdminRoleNotification && !isPersonalNotification) {

            return ResponseEntity.status(403)
                    .body("Access denied. This notification does not belong to you.");
        }

        return ResponseEntity.ok(
                notificationService.markAsRead(id));
    }

    @PutMapping("/read-all")
    public ResponseEntity<?> markAllAsRead(
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {
        int updated = notificationService.markAllAsRead(userId, role);
        return ResponseEntity.ok(java.util.Map.of("updated", updated));
    }

    // Delete Notification - ADMIN only
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteNotification(
            @PathVariable Long id,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("Access denied. ADMIN role required.");
        }

        Notification notification =
                notificationService.getNotificationById(id);

        if (notification == null) {
            return ResponseEntity.notFound().build();
        }

        notificationService.deleteNotification(id);

        return ResponseEntity.ok(
                "Notification deleted successfully");
    }
}