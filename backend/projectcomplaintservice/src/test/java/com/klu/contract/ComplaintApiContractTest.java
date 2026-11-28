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

import com.klu.client.AssignmentClient;
import com.klu.client.NotificationClient;
import com.klu.controller.ComplaintController;
import com.klu.entity.Complaint;
import com.klu.service.ComplaintService;

class ComplaintApiContractTest {

    private ComplaintService complaintService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        complaintService = mock(ComplaintService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ComplaintController(
                complaintService,
                mock(AssignmentClient.class),
                mock(NotificationClient.class))).build();
    }

    @Test
    void postComplaintsContractReturnsPersistedComplaintShape() throws Exception {
        when(complaintService.createComplaint(any(Complaint.class)))
                .thenAnswer(invocation -> {
                    Complaint saved = invocation.getArgument(0);
                    saved.setId(41L);
                    saved.setStatus("OPEN");
                    return saved;
                });

        mockMvc.perform(post("/complaints")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Water leak\","
                                + "\"description\":\"Leak by entrance\","
                                + "\"category\":\"Maintenance\","
                                + "\"priority\":\"MEDIUM\"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.userId").value(8))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void getAllComplaintsContractRequiresAdminAndReturnsArray() throws Exception {
        when(complaintService.getAllComplaints())
                .thenReturn(List.of(complaint(41L, 8L)));

        mockMvc.perform(get("/complaints")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(41));

        mockMvc.perform(get("/complaints")
                        .header("X-User-Role", "USER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getMyComplaintsContractScopesResultsToUserHeader() throws Exception {
        when(complaintService.getComplaintsByUserId(8L))
                .thenReturn(List.of(complaint(41L, 8L)));

        mockMvc.perform(get("/complaints/my")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(8));

        mockMvc.perform(get("/complaints/my")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getComplaintByIdContractReturns404AndOwnerData() throws Exception {
        when(complaintService.getComplaintById(41L))
                .thenReturn(complaint(41L, 8L));
        when(complaintService.getComplaintById(404L)).thenReturn(null);

        mockMvc.perform(get("/complaints/41")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Water leak"));

        mockMvc.perform(get("/complaints/404")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateStatusContractUsesStatusQueryParameter() throws Exception {
        Complaint current = complaint(41L, 8L);
        Complaint updated = complaint(41L, 8L);
        updated.setStatus("IN_PROGRESS");
        when(complaintService.getComplaintById(41L)).thenReturn(current);
        when(complaintService.updateComplaintStatus(41L, "IN_PROGRESS"))
                .thenReturn(updated);

        mockMvc.perform(put("/complaints/41/status")
                        .param("status", "IN_PROGRESS")
                        .header("X-User-Id", 1L)
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    private Complaint complaint(Long id, Long userId) {
        Complaint complaint = new Complaint();
        complaint.setId(id);
        complaint.setUserId(userId);
        complaint.setTitle("Water leak");
        complaint.setDescription("Leak by entrance");
        complaint.setCategory("Maintenance");
        complaint.setPriority("MEDIUM");
        complaint.setStatus("OPEN");
        return complaint;
    }
}
