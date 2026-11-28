package com.klu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.klu.client.AssignmentClient;
import com.klu.client.NotificationClient;
import com.klu.dto.NotificationRequest;
import com.klu.entity.Complaint;
import com.klu.service.ComplaintService;

class ComplaintControllerTest {

    private ComplaintService complaintService;
    private NotificationClient notificationClient;
    private ComplaintController controller;

    @BeforeEach
    void setUp() {
        complaintService = mock(ComplaintService.class);
        notificationClient = mock(NotificationClient.class);
        controller = new ComplaintController(
                complaintService, mock(AssignmentClient.class), notificationClient);
    }

    @Test
    void complaintCreationNotifiesAdminRole() {
        Complaint submitted = new Complaint();
        submitted.setTitle("Water leak");
        submitted.setDescription("Leak near the entrance");
        submitted.setCategory("Maintenance");
        submitted.setPriority("MEDIUM");
        Complaint saved = new Complaint();
        saved.setId(42L);
        saved.setTitle(submitted.getTitle());
        when(complaintService.createComplaint(submitted)).thenReturn(saved);

        ResponseEntity<?> response = controller.createComplaint(submitted, 7L, "USER");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(saved, response.getBody());
        ArgumentCaptor<NotificationRequest> request =
                ArgumentCaptor.forClass(NotificationRequest.class);
        verify(notificationClient).createNotification(request.capture(), eq("ADMIN"));
        assertNull(request.getValue().getUserId());
        assertEquals("ADMIN", request.getValue().getRecipientRole());
        assertEquals(42L, request.getValue().getComplaintId().longValue());
        assertEquals("NEW_COMPLAINT", request.getValue().getType());
    }

    @Test
    void nonUserCannotCreateComplaintOrNotifyAdmin() {
        ResponseEntity<?> response = controller.createComplaint(new Complaint(), 7L, "STAFF");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void onlyClosedComplaintsCanBeDeleted() {
        Complaint open = new Complaint();
        open.setId(42L);
        open.setStatus("RESOLVED");
        when(complaintService.getComplaintById(42L)).thenReturn(open);

        ResponseEntity<?> response = controller.deleteComplaint(42L, "ADMIN");

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        verify(complaintService, never()).deleteComplaint(42L);
    }

    @Test
    void adminCanDeleteClosedComplaint() {
        Complaint closed = new Complaint();
        closed.setId(42L);
        closed.setStatus("CLOSED");
        when(complaintService.getComplaintById(42L)).thenReturn(closed);

        ResponseEntity<?> response = controller.deleteComplaint(42L, "ADMIN");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(complaintService).deleteComplaint(42L);
    }
}
