package com.klu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.klu.entity.Notification;
import com.klu.repository.NotificationRepository;

class NotificationServiceImplTest {

    private NotificationRepository repository;
    private NotificationServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(NotificationRepository.class);
        service = new NotificationServiceImpl(repository);
    }

    @Test
    void adminGetsPersonalAndAdminRoleNotifications() {
        Notification personal = notification(1L);
        Notification admin = notification(2L);
        when(repository.findByUserId(7L)).thenReturn(List.of(personal));
        when(repository.findByRecipientRole("ADMIN")).thenReturn(List.of(admin));

        List<Notification> result = service.getNotificationsForRecipient(7L, "ADMIN");

        assertEquals(2, result.size());
        assertTrue(result.contains(personal));
        assertTrue(result.contains(admin));
    }

    @Test
    void nonAdminDoesNotReceiveAdminRoleNotifications() {
        Notification personal = notification(1L);
        when(repository.findByUserId(8L)).thenReturn(List.of(personal));

        List<Notification> result = service.getNotificationsForRecipient(8L, "STAFF");

        assertEquals(List.of(personal), result);
        verify(repository, never()).findByRecipientRole("ADMIN");
    }

    @Test
    void markingAllReadIncludesAdminRoleNotifications() {
        Notification personal = notification(1L);
        Notification admin = notification(2L);
        when(repository.findByUserIdAndIsRead(7L, false)).thenReturn(List.of(personal));
        when(repository.findByRecipientRoleAndIsRead("ADMIN", false))
                .thenReturn(List.of(admin));

        int updated = service.markAllAsRead(7L, "ADMIN");

        assertEquals(2, updated);
        assertTrue(personal.isRead());
        assertTrue(admin.isRead());
        verify(repository).saveAll(List.of(personal, admin));
    }

    @Test
    void createResetsIdAndReadStateAndSetsCreatedTime() {
        Notification request = notification(55L);
        request.setRead(true);
        when(repository.save(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Notification saved = service.createNotification(request);

        assertNull(saved.getId());
        assertFalse(saved.isRead());
        assertNotNull(saved.getCreatedAt());
        verify(repository).save(request);
    }

    @Test
    void unreadAdminNotificationsIncludePersonalAndRoleRecipients() {
        Notification personal = notification(1L);
        Notification admin = notification(2L);
        when(repository.findByUserIdAndIsRead(7L, false))
                .thenReturn(List.of(personal));
        when(repository.findByRecipientRoleAndIsRead("ADMIN", false))
                .thenReturn(List.of(admin));

        List<Notification> result = service.getUnreadNotifications(7L, "ADMIN");

        assertEquals(2, result.size());
        assertTrue(result.contains(personal));
        assertTrue(result.contains(admin));
    }

    @Test
    void markAsReadReturnsNullWhenNotificationDoesNotExist() {
        when(repository.findById(404L)).thenReturn(java.util.Optional.empty());

        assertNull(service.markAsRead(404L));
        verify(repository, never()).save(any(Notification.class));
    }

    @Test
    void deleteMissingNotificationReportsNotFound() {
        when(repository.existsById(404L)).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> service.deleteNotification(404L));
        verify(repository, never()).deleteById(404L);
    }

    private Notification notification(Long id) {
        Notification notification = new Notification();
        notification.setId(id);
        return notification;
    }
}
