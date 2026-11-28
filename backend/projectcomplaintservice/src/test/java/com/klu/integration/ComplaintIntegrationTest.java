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

import com.klu.client.AssignmentClient;
import com.klu.client.NotificationClient;
import com.klu.repository.ComplaintRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ComplaintIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ComplaintRepository complaintRepository;

    @MockBean
    private AssignmentClient assignmentClient;

    @MockBean
    private NotificationClient notificationClient;

    @TempDir
    private Path temporaryHome;

    private String previousUserHome;

    @BeforeEach
    void isolateDatabaseAndEvidenceStorage() {
        complaintRepository.deleteAll();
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
    void createsComplaintPersistsItAndEnforcesOwnerAccess() throws Exception {
        String response = mockMvc.perform(post("/complaints")
                        .header("X-User-Id", 42L)
                        .header("X-User-Role", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Water leak\","
                                + "\"description\":\"Leak by entrance\","
                                + "\"category\":\"Maintenance\","
                                + "\"priority\":\"MEDIUM\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.userId").value(42))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(response).get("id").asLong();

        mockMvc.perform(get("/complaints/{id}", id)
                        .header("X-User-Id", 42L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Water leak"));

        mockMvc.perform(get("/complaints/my")
                        .header("X-User-Id", 42L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));

        mockMvc.perform(get("/complaints/{id}", id)
                        .header("X-User-Id", 99L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isForbidden());

        org.junit.jupiter.api.Assertions.assertTrue(
                complaintRepository.findById(id).isPresent());
    }

    @Test
    void updatesStatusAndReadsPersistedChange() throws Exception {
        long id = createComplaint();

        mockMvc.perform(put("/complaints/{id}/status", id)
                        .param("status", "IN_PROGRESS")
                        .header("X-User-Id", 0L)
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(get("/complaints/{id}", id)
                        .header("X-User-Id", 0L)
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void multipartEvidenceIsStoredAndRetrievableOnlyByAuthorizedOwner() throws Exception {
        MockMultipartFile image = new MockMultipartFile(
                "file", "evidence.png", "image/png",
                new byte[] {(byte) 0x89, 'P', 'N', 'G'});

        String response = mockMvc.perform(multipart("/complaints")
                        .file(image)
                        .param("title", "Broken light")
                        .param("description", "Light is out")
                        .param("category", "Electrical")
                        .param("priority", "HIGH")
                        .header("X-User-Id", 52L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalEvidenceName").value("evidence.png"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(response).get("id").asLong();

        mockMvc.perform(get("/complaints/{id}/evidence/original", id)
                        .header("X-User-Id", 99L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/complaints/{id}/evidence/original", id)
                        .header("X-User-Id", 52L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));
    }

    @Test
    void rejectsUnsupportedEvidenceTypeAndOversizedEvidence() throws Exception {
        MockMultipartFile textFile = new MockMultipartFile(
                "file", "notes.txt", "text/plain", "not an image".getBytes());
        mockMvc.perform(multipart("/complaints")
                        .file(textFile)
                        .param("title", "Broken light")
                        .param("description", "Light is out")
                        .param("category", "Electrical")
                        .param("priority", "HIGH")
                        .header("X-User-Id", 52L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Only JPG, PNG and WebP")));

        MockMultipartFile oversized = new MockMultipartFile(
                "file", "large.png", "image/png", new byte[5 * 1024 * 1024 + 1]);
        mockMvc.perform(multipart("/complaints")
                        .file(oversized)
                        .param("title", "Broken light")
                        .param("description", "Light is out")
                        .param("category", "Electrical")
                        .param("priority", "HIGH")
                        .header("X-User-Id", 52L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("5 MB or smaller")));
    }

    @Test
    void rejectsInvalidRoleAndInvalidStatus() throws Exception {
        mockMvc.perform(post("/complaints")
                        .header("X-User-Id", 42L)
                        .header("X-User-Role", "STAFF")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        long id = createComplaint();
        mockMvc.perform(put("/complaints/{id}/status", id)
                        .param("status", "NOT_A_STATUS")
                        .header("X-User-Id", 0L)
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isBadRequest());
    }

    private long createComplaint() throws Exception {
        String response = mockMvc.perform(post("/complaints")
                        .header("X-User-Id", 42L)
                        .header("X-User-Role", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Water leak\","
                                + "\"description\":\"Leak by entrance\","
                                + "\"category\":\"Maintenance\","
                                + "\"priority\":\"MEDIUM\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build().readTree(response).get("id").asLong();
    }
}
