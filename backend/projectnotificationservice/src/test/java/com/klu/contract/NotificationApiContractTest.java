package com.klu.contract;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.klu.controller.NotificationController;
import com.klu.entity.Notification;
import com.klu.service.NotificationService;

class NotificationApiContractTest {

    private NotificationService notificationService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        notificationService = mock(NotificationService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
                new NotificationController(notificationService)).build();
    }

    @Test
    void createNotificationContractRequiresTrustedRoleAndRecipient() throws Exception {
        when(notificationService.createNotification(any(Notification.class)))
                .thenAnswer(invocation -> {
                    Notification saved = invocation.getArgument(0);
                    saved.setId(11L);
                    return saved;
                });

        mockMvc.perform(post("/notifications")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":8,\"complaintId\":41,"
                                + "\"message\":\"Status changed\","
                                + "\"type\":\"STATUS_UPDATE\"}"))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.userId").value(8))
                .andExpect(jsonPath("$.complaintId").value(41));

        mockMvc.perform(post("/notifications")
                        .header("X-User-Role", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":8,\"complaintId\":41,"
                                + "\"message\":\"Status changed\","
                                + "\"type\":\"STATUS_UPDATE\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/notifications")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"complaintId\":41,"
                                + "\"message\":\"Missing recipient\","
                                + "\"type\":\"STATUS_UPDATE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getMyNotificationsContractIncludesUserAndRoleHeaders() throws Exception {
        Notification item = notification(11L, 8L);
        when(notificationService.getNotificationsForRecipient(8L, "USER"))
                .thenReturn(List.of(item));

        mockMvc.perform(get("/notifications/my")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(11))
                .andExpect(jsonPath("$[0].userId").value(8));
    }

    @Test
    void getByIdContractReturnsNotFoundAndDeniesOtherUsers() throws Exception {
        when(notificationService.getNotificationById(11L))
                .thenReturn(notification(11L, 8L));
        when(notificationService.getNotificationById(404L)).thenReturn(null);

        mockMvc.perform(get("/notifications/11")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11));

        mockMvc.perform(get("/notifications/11")
                        .header("X-User-Id", 9L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/notifications/404")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unreadAndReadEndpointsUseTheExistingRoutes() throws Exception {
        when(notificationService.getUnreadNotifications(8L, "USER"))
                .thenReturn(List.of(notification(11L, 8L)));
        when(notificationService.getNotificationById(11L))
                .thenReturn(notification(11L, 8L));
        when(notificationService.markAsRead(11L))
                .thenReturn(notification(11L, 8L));

        mockMvc.perform(get("/notifications/my/unread")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(11));

        mockMvc.perform(put("/notifications/11/read")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk());
    }

    private Notification notification(Long id, Long userId) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setUserId(userId);
        notification.setComplaintId(41L);
        notification.setMessage("Status changed");
        notification.setType("STATUS_UPDATE");
        return notification;
    }
}
