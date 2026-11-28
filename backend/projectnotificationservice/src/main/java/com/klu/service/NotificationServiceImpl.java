package com.klu.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

import com.klu.entity.Notification;
import com.klu.repository.NotificationRepository;

@Service
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationServiceImpl(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Override
    public Notification createNotification(Notification notification) {

        notification.setId(null);
        notification.setRead(false);
        notification.setCreatedAt(LocalDateTime.now());

        return notificationRepository.save(notification);
    }

    @Override
    public List<Notification> getAllNotifications() {

        return notificationRepository.findAll();
    }

    @Override
    public Notification getNotificationById(Long id) {

        return notificationRepository.findById(id).orElse(null);
    }

    @Override
    public List<Notification> getNotificationsByUserId(Long userId) {

        return notificationRepository.findByUserId(userId);
    }

    @Override
    public List<Notification> getNotificationsForRecipient(Long userId, String role) {
        List<Notification> notifications =
                new ArrayList<>(notificationRepository.findByUserId(userId));
        if ("ADMIN".equalsIgnoreCase(role)) {
            notifications.addAll(notificationRepository.findByRecipientRole("ADMIN"));
        }
        notifications.sort(Comparator.comparing(
                Notification::getCreatedAt,
                Comparator.nullsLast(Comparator.naturalOrder())).reversed());
        return notifications;
    }

    @Override
    public List<Notification> getNotificationsByComplaintId(
            Long complaintId) {

        return notificationRepository.findByComplaintId(complaintId);
    }

    @Override
    public List<Notification> getUnreadNotifications(Long userId, String role) {
        List<Notification> notifications =
                new ArrayList<>(notificationRepository.findByUserIdAndIsRead(userId, false));
        if ("ADMIN".equalsIgnoreCase(role)) {
            notifications.addAll(notificationRepository.findByRecipientRoleAndIsRead("ADMIN", false));
        }
        notifications.sort(Comparator.comparing(
                Notification::getCreatedAt,
                Comparator.nullsLast(Comparator.naturalOrder())).reversed());
        return notifications;
    }

    @Override
    public Notification markAsRead(Long id) {

        Notification notification = getNotificationById(id);

        if (notification == null) {
            return null;
        }

        notification.setRead(true);

        return notificationRepository.save(notification);
    }

    @Override
    public int markAllAsRead(Long userId, String role) {
        List<Notification> unread =
                new ArrayList<>(notificationRepository.findByUserIdAndIsRead(userId, false));
        if ("ADMIN".equalsIgnoreCase(role)) {
            unread.addAll(notificationRepository.findByRecipientRoleAndIsRead("ADMIN", false));
        }
        unread.forEach(notification -> notification.setRead(true));
        notificationRepository.saveAll(unread);
        return unread.size();
    }

    @Override
    public void deleteNotification(Long id) {

        if (!notificationRepository.existsById(id)) {
            throw new IllegalArgumentException(
                    "Notification not found with id: " + id);
        }

        notificationRepository.deleteById(id);
    }
}