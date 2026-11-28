package com.klu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.klu.client.ComplaintClient;
import com.klu.client.NotificationClient;
import com.klu.dto.NotificationRequest;
import com.klu.entity.Assignment;
import com.klu.repository.AssignmentRepository;

class AssignmentServiceImplTest {

    private AssignmentRepository assignmentRepository;
    private NotificationClient notificationClient;
    private final ComplaintClient complaintClient = mock(ComplaintClient.class);
    private AssignmentServiceImpl service;

    @BeforeEach
    void setUp() {
        assignmentRepository = mock(AssignmentRepository.class);
        notificationClient = mock(NotificationClient.class);
        service = new AssignmentServiceImpl(
                assignmentRepository,
                notificationClient,
                complaintClient);
    }

    @Test
    void staffStatusChangeNotifiesComplaintOwnerAndAdmin() {
        Assignment assignment = new Assignment();
        assignment.setId(3L);
        assignment.setComplaintId(12L);
        assignment.setUserId(7L);
        assignment.setStatus("ASSIGNED");
        when(assignmentRepository.findById(3L)).thenReturn(Optional.of(assignment));
        when(assignmentRepository.save(any(Assignment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.updateAssignmentStatus(3L, "IN_PROGRESS", null, null, "STAFF");

        ArgumentCaptor<NotificationRequest> requests =
                ArgumentCaptor.forClass(NotificationRequest.class);
        verify(notificationClient, times(2)).createNotification(
                requests.capture(), org.mockito.ArgumentMatchers.eq("ADMIN"));
        assertEquals(7L, requests.getAllValues().get(0).getUserId().longValue());
        assertEquals("ADMIN", requests.getAllValues().get(1).getRecipientRole());
        assertNull(requests.getAllValues().get(1).getUserId());
    }

    @Test
    void createAssignmentInitializesStatusAndNotifiesOwnerAndStaff() {
        Assignment request = assignment();
        when(assignmentRepository.findFirstByComplaintIdOrderByAssignedAtDesc(12L))
                .thenReturn(Optional.empty());
        when(assignmentRepository.save(any(Assignment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Assignment saved = service.createAssignment(request);

        assertEquals("ASSIGNED", saved.getStatus());
        org.junit.jupiter.api.Assertions.assertNotNull(saved.getAssignedAt());
        ArgumentCaptor<NotificationRequest> notifications =
                ArgumentCaptor.forClass(NotificationRequest.class);
        verify(notificationClient, times(2)).createNotification(
                notifications.capture(),
                org.mockito.ArgumentMatchers.eq("ADMIN"));
        assertEquals(10L, notifications.getAllValues().get(0).getUserId());
        assertEquals(20L, notifications.getAllValues().get(1).getUserId());
    }

    @Test
    void createAssignmentReassignsCurrentComplaintAndClearsReviewState() {
        Assignment existing = assignment();
        existing.setId(3L);
        existing.setStatus("REWORK");
        existing.setVerificationStatus("REJECTED");
        existing.setRejectionReason("Incomplete");
        Assignment update = assignment();
        update.setStaffId(21L);
        update.setDepartment("Electrical");
        when(assignmentRepository
                .findFirstByComplaintIdOrderByAssignedAtDesc(12L))
                .thenReturn(Optional.of(existing));
        when(assignmentRepository.save(existing)).thenReturn(existing);

        Assignment saved = service.createAssignment(update);

        assertEquals("ASSIGNED", saved.getStatus());
        assertEquals(21L, saved.getStaffId());
        assertEquals("Electrical", saved.getDepartment());
        assertNull(saved.getVerificationStatus());
        assertNull(saved.getRejectionReason());
        verify(assignmentRepository).save(existing);
    }

    @Test
    void submitResolutionPersistsPendingReviewAndNotifiesUserAndAdmin() {
        Assignment assignment = assignment();
        assignment.setId(3L);
        assignment.setStatus("IN_PROGRESS");
        when(assignmentRepository.findById(3L)).thenReturn(Optional.of(assignment));
        when(assignmentRepository.save(assignment)).thenReturn(assignment);

        Assignment saved = service.submitResolution(
                3L, "Repaired the pipe", "test-evidence.png",
                "evidence.png", "image/png", 4L);

        assertEquals("RESOLVED", saved.getStatus());
        assertEquals("PENDING", saved.getVerificationStatus());
        assertEquals("/assignments/3/evidence/resolution",
                saved.getResolutionProofUrl());
        verify(notificationClient, times(2)).createNotification(
                any(NotificationRequest.class),
                org.mockito.ArgumentMatchers.eq("ADMIN"));
    }

    @Test
    void approvingResolutionClosesAssignmentAndRecordsApproval() {
        Assignment assignment = assignment();
        assignment.setId(3L);
        assignment.setStatus("RESOLVED");
        assignment.setVerificationStatus("PENDING");
        when(assignmentRepository.findById(3L)).thenReturn(Optional.of(assignment));
        when(assignmentRepository.save(assignment)).thenReturn(assignment);

        Assignment saved = service.verifyResolution(3L, true, "");

        assertEquals("CLOSED", saved.getStatus());
        assertEquals("APPROVED", saved.getVerificationStatus());
        assertNull(saved.getRejectionReason());
        verify(assignmentRepository).save(assignment);
    }

    @Test
    void rejectingResolutionRequiresReasonAndMovesAssignmentToRework() {
        Assignment assignment = assignment();
        assignment.setId(3L);
        assignment.setStatus("RESOLVED");
        assignment.setVerificationStatus("PENDING");
        when(assignmentRepository.findById(3L)).thenReturn(Optional.of(assignment));

        assertThrows(IllegalArgumentException.class,
                () -> service.verifyResolution(3L, false, " "));
        verify(assignmentRepository, never()).save(assignment);

        when(assignmentRepository.save(assignment)).thenReturn(assignment);
        Assignment saved = service.verifyResolution(3L, false, "Please add a photo");

        assertEquals("REWORK", saved.getStatus());
        assertEquals("REJECTED", saved.getVerificationStatus());
        assertEquals("Please add a photo", saved.getRejectionReason());
    }

    @Test
    void resolutionCannotBeVerifiedTwice() {
        Assignment assignment = assignment();
        assignment.setId(3L);
        assignment.setStatus("CLOSED");
        assignment.setVerificationStatus("APPROVED");
        when(assignmentRepository.findById(3L)).thenReturn(Optional.of(assignment));

        assertThrows(IllegalStateException.class,
                () -> service.verifyResolution(3L, false, "reopen"));
        verify(assignmentRepository, never()).save(assignment);
    }

    @Test
    void complaintSyncFailureIsReportedAfterResolutionSave() {
        Assignment assignment = assignment();
        assignment.setId(3L);
        when(assignmentRepository.findById(3L)).thenReturn(Optional.of(assignment));
        when(assignmentRepository.save(assignment)).thenReturn(assignment);
        org.mockito.Mockito.doThrow(new IllegalStateException("service offline"))
                .when(complaintClient).updateStatus(12L, "RESOLVED", 0L, "ADMIN");

        assertThrows(IllegalStateException.class,
                () -> service.submitResolution(
                        3L, "Resolved", "evidence", "evidence.png",
                        "image/png", 10L));
        verify(notificationClient, never()).createNotification(
                any(NotificationRequest.class),
                org.mockito.ArgumentMatchers.eq("ADMIN"));
    }

    private Assignment assignment() {
        Assignment assignment = new Assignment();
        assignment.setComplaintId(12L);
        assignment.setUserId(10L);
        assignment.setStaffId(20L);
        assignment.setDepartment("Maintenance");
        return assignment;
    }
}
