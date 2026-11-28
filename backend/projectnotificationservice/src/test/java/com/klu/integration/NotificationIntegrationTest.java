package com.klu.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.klu.repository.NotificationRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationRepository notificationRepository;

    @BeforeEach
    void clearNotifications() {
        notificationRepository.deleteAll();
    }

    @Test
    void createdNotificationIsPersistedAndVisibleOnlyToItsUser() throws Exception {
        String response = mockMvc.perform(post("/notifications")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":8,\"complaintId\":41,"
                                + "\"message\":\"Complaint updated\","
                                + "\"type\":\"STATUS_UPDATE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(8))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(response).get("id").asLong();

        mockMvc.perform(get("/notifications/my")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));

        mockMvc.perform(get("/notifications/my")
                        .header("X-User-Id", 9L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void adminRoleNotificationIsVisibleAndCanBeMarkedReadByAdmin() throws Exception {
        String response = mockMvc.perform(post("/notifications")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientRole\":\"ADMIN\","
                                + "\"complaintId\":42,"
                                + "\"message\":\"New complaint submitted\","
                                + "\"type\":\"NEW_COMPLAINT\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(response).get("id").asLong();

        mockMvc.perform(get("/notifications/my")
                        .header("X-User-Id", 1L)
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].recipientRole").value("ADMIN"));

        mockMvc.perform(put("/notifications/{id}/read", id)
                        .header("X-User-Id", 1L)
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk());

        org.junit.jupiter.api.Assertions.assertTrue(
                notificationRepository.findById(id).orElseThrow().isRead());
    }

    @Test
    void nonAdminCannotCreateNotificationAndInvalidRecipientIsRejected() throws Exception {
        mockMvc.perform(post("/notifications")
                        .header("X-User-Role", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":8,\"complaintId\":41,"
                                + "\"message\":\"Message\",\"type\":\"TYPE\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/notifications")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"complaintId\":41,"
                                + "\"message\":\"Message\",\"type\":\"TYPE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unreadEndpointAndMarkAllReadUseRecipientScope() throws Exception {
        mockMvc.perform(post("/notifications")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":8,\"complaintId\":41,"
                                + "\"message\":\"Message\",\"type\":\"TYPE\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/notifications/my/unread")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].userId").value(8));

        mockMvc.perform(put("/notifications/read-all")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(1));
    }
}
