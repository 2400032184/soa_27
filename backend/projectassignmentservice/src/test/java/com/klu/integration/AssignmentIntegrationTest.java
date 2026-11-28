package com.klu.integration;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.klu.client.ComplaintClient;
import com.klu.client.NotificationClient;
import com.klu.client.UserClient;
import com.klu.repository.AssignmentRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AssignmentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AssignmentRepository assignmentRepository;

    @MockBean
    private ComplaintClient complaintClient;

    @MockBean
    private NotificationClient notificationClient;

    @MockBean
    private UserClient userClient;

    @TempDir
    private Path temporaryHome;

    private String previousUserHome;

    @BeforeEach
    void isolateDatabaseAndEvidenceStorage() {
        assignmentRepository.deleteAll();
        previousUserHome = System.getProperty("user.home");
        System.setProperty("user.home", temporaryHome.toString());
    }

    @AfterEach
    void restoreUserHome() {
        if (previousUserHome == null) {
            System.clearProperty("user.home");
        } else {
            System.setProperty("user.home", previousUserHome);
        }
    }

    @Test
    void assignmentResolutionAndAdminApprovalPersistCompleteWorkflow() throws Exception {
        long id = createAssignment();

        mockMvc.perform(get("/assignments/my")
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));

        mockMvc.perform(get("/assignments/{id}", id)
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.staffId").value(20));

        mockMvc.perform(put("/assignments/{id}/status", id)
                        .param("status", "IN_PROGRESS")
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        MockMultipartFile evidence = new MockMultipartFile(
                "file", "resolution.png", "image/png",
                new byte[] {(byte) 0x89, 'P', 'N', 'G'});
        mockMvc.perform(multipart("/assignments/{id}/resolution", id)
                        .file(evidence)
                        .param("resolutionNote", "Repaired the pipe")
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"));

        mockMvc.perform(get("/assignments/{id}/evidence/resolution", id)
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        mockMvc.perform(get("/assignments/{id}/evidence/resolution", id)
                        .header("X-User-Id", 21L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/assignments/{id}/verify", id)
                        .param("approved", "true")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.verificationStatus").value("APPROVED"));

        mockMvc.perform(get("/assignments/{id}", id)
                        .header("X-User-Id", 0L)
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
        org.junit.jupiter.api.Assertions.assertEquals(
                "CLOSED", assignmentRepository.findById(id).orElseThrow().getStatus());
    }

    @Test
    void staffCannotUpdateAnotherStaffMembersAssignmentOrCloseIt() throws Exception {
        long id = createAssignment();

        mockMvc.perform(put("/assignments/{id}/status", id)
                        .param("status", "IN_PROGRESS")
                        .header("X-User-Id", 21L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/assignments/{id}/status", id)
                        .param("status", "CLOSED")
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isForbidden());

        org.junit.jupiter.api.Assertions.assertEquals(
                "ASSIGNED", assignmentRepository.findById(id).orElseThrow().getStatus());
    }

    @Test
    void rejectsUnsupportedResolutionFileAndMissingNotes() throws Exception {
        long id = createAssignment();
        MockMultipartFile textFile = new MockMultipartFile(
                "file", "notes.txt", "text/plain", "not an image".getBytes());

        mockMvc.perform(multipart("/assignments/{id}/resolution", id)
                        .file(textFile)
                        .param("resolutionNote", "Done")
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("only while IN_PROGRESS or REWORK")));

        mockMvc.perform(put("/assignments/{id}/status", id)
                        .param("status", "IN_PROGRESS")
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isOk());

        mockMvc.perform(multipart("/assignments/{id}/resolution", id)
                        .file(textFile)
                        .param("resolutionNote", "Done")
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Only JPG, PNG and WebP")));

        MockMultipartFile image = new MockMultipartFile(
                "file", "evidence.png", "image/png", new byte[] {1, 2, 3});
        mockMvc.perform(multipart("/assignments/{id}/resolution", id)
                        .file(image)
                        .param("resolutionNote", " ")
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Resolution notes are required")));

        MockMultipartFile oversized = new MockMultipartFile(
                "file", "large.png", "image/png", new byte[5 * 1024 * 1024 + 1]);
        mockMvc.perform(multipart("/assignments/{id}/resolution", id)
                        .file(oversized)
                        .param("resolutionNote", "Done")
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("5 MB or smaller")));
    }

    @Test
    void adminCannotCloseAssignmentUntilResolutionIsApproved() throws Exception {
        long id = createAssignment();
        mockMvc.perform(put("/assignments/{id}/status", id)
                        .param("status", "CLOSED")
                        .header("X-User-Id", 0L)
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isConflict());
    }

    private long createAssignment() throws Exception {
        String response = mockMvc.perform(post("/assignments")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"complaintId\":5,\"userId\":10,"
                                + "\"department\":\"Maintenance\",\"staffId\":20}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(response).get("id").asLong();
    }
}
