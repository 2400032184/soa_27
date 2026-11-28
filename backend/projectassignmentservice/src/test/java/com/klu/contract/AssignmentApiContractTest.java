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

import com.klu.controller.AssignmentController;
import com.klu.entity.Assignment;
import com.klu.service.AssignmentService;

class AssignmentApiContractTest {

    private AssignmentService assignmentService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        assignmentService = mock(AssignmentService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
                new AssignmentController(assignmentService)).build();
    }

    @Test
    void postAssignmentsContractRequiresAdminAndReturnsAssignment() throws Exception {
        when(assignmentService.createAssignment(any(Assignment.class)))
                .thenAnswer(invocation -> {
                    Assignment saved = invocation.getArgument(0);
                    saved.setId(7L);
                    saved.setStatus("ASSIGNED");
                    return saved;
                });

        mockMvc.perform(post("/assignments")
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"complaintId\":41,\"userId\":8,"
                                + "\"department\":\"Maintenance\",\"staffId\":20}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.complaintId").value(41))
                .andExpect(jsonPath("$.status").value("ASSIGNED"));

        mockMvc.perform(post("/assignments")
                        .header("X-User-Role", "STAFF")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getAllAndMyAssignmentsContractUseRoleAndUserHeaders() throws Exception {
        when(assignmentService.getAllAssignments())
                .thenReturn(List.of(assignment(7L, 8L, 20L)));
        when(assignmentService.getAssignmentsByStaffId(20L))
                .thenReturn(List.of(assignment(7L, 8L, 20L)));

        mockMvc.perform(get("/assignments")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7));

        mockMvc.perform(get("/assignments/my")
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].staffId").value(20));

        mockMvc.perform(get("/assignments/my")
                        .header("X-User-Id", 8L)
                        .header("X-User-Role", "USER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getAssignmentByIdContractRestrictsAccessToAssignedStaff() throws Exception {
        when(assignmentService.getAssignmentById(7L))
                .thenReturn(assignment(7L, 8L, 20L));

        mockMvc.perform(get("/assignments/7")
                        .header("X-User-Id", 20L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.staffId").value(20));

        mockMvc.perform(get("/assignments/7")
                        .header("X-User-Id", 21L)
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isForbidden());
    }

    @Test
    void verifyContractRequiresAdminAndUsesApprovedQueryParameter() throws Exception {
        Assignment approved = assignment(7L, 8L, 20L);
        approved.setStatus("CLOSED");
        approved.setVerificationStatus("APPROVED");
        when(assignmentService.verifyResolution(7L, true, ""))
                .thenReturn(approved);

        mockMvc.perform(put("/assignments/7/verify")
                        .param("approved", "true")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("APPROVED"))
                .andExpect(jsonPath("$.status").value("CLOSED"));

        mockMvc.perform(put("/assignments/7/verify")
                        .param("approved", "true")
                        .header("X-User-Role", "STAFF"))
                .andExpect(status().isForbidden());
    }

    private Assignment assignment(Long id, Long userId, Long staffId) {
        Assignment assignment = new Assignment();
        assignment.setId(id);
        assignment.setComplaintId(41L);
        assignment.setUserId(userId);
        assignment.setStaffId(staffId);
        assignment.setDepartment("Maintenance");
        assignment.setStatus("ASSIGNED");
        return assignment;
    }
}
