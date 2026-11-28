package com.klu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.klu.entity.Assignment;
import com.klu.service.AssignmentService;

class AssignmentControllerTest {

    private AssignmentService assignmentService;
    private AssignmentController controller;

    @BeforeEach
    void setUp() {
        assignmentService = mock(AssignmentService.class);
        controller = new AssignmentController(assignmentService);
    }

    @Test
    void userCanReadAssignmentsForTheirComplaintOnly() {
        Assignment own = assignment(12L, 34L);
        Assignment other = assignment(99L, 56L);
        when(assignmentService.getAssignmentsByComplaintId(7L))
                .thenReturn(List.of(own, other));

        ResponseEntity<?> response =
                controller.getAssignmentsByComplaintId(7L, 12L, "USER");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(own), response.getBody());
    }

    @Test
    void staffCanReadAssignmentsAssignedToThemOnly() {
        Assignment own = assignment(12L, 34L);
        Assignment other = assignment(99L, 56L);
        when(assignmentService.getAssignmentsByComplaintId(7L))
                .thenReturn(List.of(own, other));

        ResponseEntity<?> response =
                controller.getAssignmentsByComplaintId(7L, 34L, "STAFF");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(own), response.getBody());
    }

    @Test
    void userCannotReadAnotherUsersAssignment() {
        when(assignmentService.getAssignmentsByComplaintId(7L))
                .thenReturn(List.of(assignment(99L, 56L)));

        ResponseEntity<?> response =
                controller.getAssignmentsByComplaintId(7L, 12L, "USER");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    private Assignment assignment(Long userId, Long staffId) {
        Assignment assignment = new Assignment();
        assignment.setUserId(userId);
        assignment.setStaffId(staffId);
        return assignment;
    }
}
