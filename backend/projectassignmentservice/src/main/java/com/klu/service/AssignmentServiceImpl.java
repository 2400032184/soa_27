package com.klu.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.klu.client.NotificationClient;
import com.klu.client.ComplaintClient;
import com.klu.dto.NotificationRequest;
import com.klu.entity.Assignment;
import com.klu.repository.AssignmentRepository;

@Service
public class AssignmentServiceImpl implements AssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final NotificationClient notificationClient;
    private final ComplaintClient complaintClient;

    public AssignmentServiceImpl(
            AssignmentRepository assignmentRepository,
            NotificationClient notificationClient,
            ComplaintClient complaintClient) {
        this.assignmentRepository = assignmentRepository;
        this.notificationClient = notificationClient;
        this.complaintClient = complaintClient;
    }

    @Override
    public Assignment createAssignment(Assignment assignment) {

        Assignment existing = getCurrentAssignmentByComplaintId(
                assignment.getComplaintId());

        Assignment saved;

        if (existing != null) {

            // Reassign the existing complaint
            existing.setUserId(assignment.getUserId());
            existing.setDepartment(assignment.getDepartment());
            existing.setStaffId(assignment.getStaffId());
            existing.setStatus("ASSIGNED");
            existing.setAssignedAt(LocalDateTime.now());
            existing.setVerificationStatus(null);
            existing.setRejectionReason(null);

            saved = assignmentRepository.save(existing);

        } else {

            assignment.setId(null);
            assignment.setStatus("ASSIGNED");
            assignment.setAssignedAt(LocalDateTime.now());
            assignment.setVerificationStatus(null);
            assignment.setRejectionReason(null);

            saved = assignmentRepository.save(assignment);
        }

        sendAssignmentNotifications(saved);

        try {
            complaintClient.updateStatus(saved.getComplaintId(), "ASSIGNED", 0L, "ADMIN");
        } catch (Exception ignored) {
            // Assignment persistence must not be silently treated as complaint synchronization.
        }

        return saved;
    }

    @Override
    public List<Assignment> getAllAssignments() {

        return assignmentRepository.findAll();
    }

    @Override
    public Assignment getAssignmentById(Long id) {

        return assignmentRepository.findById(id).orElse(null);
    }

    @Override
    public List<Assignment> getAssignmentsByComplaintId(Long complaintId) {

        return assignmentRepository.findByComplaintId(complaintId);
    }

    @Override
    public List<Assignment> getAssignmentsByStaffId(Long staffId) {

        return assignmentRepository.findByStaffId(staffId);
    }

    @Override
    public List<Assignment> getAssignmentsByDepartment(String department) {

        return assignmentRepository.findByDepartment(department);
    }

    @Override
    public List<Assignment> getAssignmentsByStatus(String status) {

        return assignmentRepository.findByStatus(status);
    }

    @Override
    public Assignment getCurrentAssignmentByComplaintId(Long complaintId) {

        return assignmentRepository
                .findFirstByComplaintIdOrderByAssignedAtDesc(complaintId)
                .orElse(null);
    }

    @Override
    public Assignment updateAssignmentStatus(
            Long id, String status, String resolutionNote, String resolutionProofUrl, String actorRole) {

        Assignment assignment = getAssignmentById(id);

        if (assignment == null) {
            return null;
        }

        String previousStatus = assignment.getStatus();

        assignment.setStatus(status);
        if (resolutionNote != null) assignment.setResolutionNote(resolutionNote);
        if (resolutionProofUrl != null) assignment.setResolutionProofUrl(resolutionProofUrl);

        Assignment updated = assignmentRepository.save(assignment);

        try {
            complaintClient.updateStatus(
                    updated.getComplaintId(),
                    status,
                    0L,
                    "ADMIN");
        } catch (Exception ignored) {
            // Assignment and complaint remain separately tracked; the next audit refresh resyncs by status.
        }

        if (previousStatus == null
                || !previousStatus.equalsIgnoreCase(status)) {

            sendNotification(
                    updated.getUserId(),
                    updated.getComplaintId(),
                    "The assignment status for complaint ID "
                            + updated.getComplaintId()
                            + " has changed to " + status + ".",
                    "STATUS_UPDATE");

            if ("STAFF".equalsIgnoreCase(actorRole)) {
                sendRoleNotification(
                        "ADMIN",
                        updated.getComplaintId(),
                        "Staff updated complaint ID " + updated.getComplaintId()
                                + " to " + status + ".",
                        "STATUS_UPDATE");
            }
        }

        return updated;
    }

    @Override
    public Assignment updateAssignment(
            Long id, Assignment updatedAssignment) {

        Assignment assignment = getAssignmentById(id);

        if (assignment == null) {
            return null;
        }

        assignment.setDepartment(updatedAssignment.getDepartment());
        assignment.setStaffId(updatedAssignment.getStaffId());
        assignment.setStatus("ASSIGNED");
        assignment.setAssignedAt(LocalDateTime.now());

        Assignment saved = assignmentRepository.save(assignment);

        sendAssignmentNotifications(saved);

        try {
            complaintClient.updateStatus(saved.getComplaintId(), "ASSIGNED", 0L, "ADMIN");
        } catch (Exception ignored) {
            // Assignment persistence must not be silently treated as complaint synchronization.
        }

        return saved;
    }

    @Override
    public void deleteAssignment(Long id) {

        assignmentRepository.deleteById(id);
    }

    @Override
    public Assignment submitResolution(Long id, String resolutionNote, String evidencePath,
            String evidenceName, String evidenceType, Long evidenceSize) {
        Assignment assignment = getAssignmentById(id);
        if (assignment == null) return null;
        assignment.setStatus("RESOLVED");
        assignment.setResolutionNote(resolutionNote);
        assignment.setResolutionEvidencePath(evidencePath);
        assignment.setResolutionEvidenceName(evidenceName);
        assignment.setResolutionEvidenceType(evidenceType);
        assignment.setResolutionEvidenceSize(evidenceSize);
        assignment.setResolutionProofUrl(
                "/assignments/" + id + "/evidence/resolution");
        assignment.setVerificationStatus("PENDING");
        Assignment saved = assignmentRepository.save(assignment);
        try {
            complaintClient.updateStatus(saved.getComplaintId(), "RESOLVED", 0L, "ADMIN");
        } catch (Exception ignored) {
            throw new IllegalStateException("Resolution saved, but complaint status could not be synchronized.");
        }
        sendNotification(saved.getUserId(), saved.getComplaintId(),
                "Your complaint (ID: " + saved.getComplaintId()
                        + ") is awaiting resolution verification.",
                "VERIFICATION_REQUEST");
        sendRoleNotification(
                "ADMIN",
                saved.getComplaintId(),
                "Complaint ID " + saved.getComplaintId()
                        + " is ready for resolution verification.",
                "VERIFICATION_REQUEST");
        return saved;
    }

    @Override
    public Assignment verifyResolution(Long id, boolean approved, String reason) {
        Assignment assignment = getAssignmentById(id);
        if (assignment == null) return null;
        if (!"PENDING".equalsIgnoreCase(assignment.getVerificationStatus())
                || !"RESOLVED".equalsIgnoreCase(assignment.getStatus())) {
            throw new IllegalStateException("Only a pending resolved assignment can be verified.");
        }
        if (approved) {
            assignment.setVerificationStatus("APPROVED");
            assignment.setStatus("CLOSED");
            assignment.setRejectionReason(null);
        } else {
            if (reason == null || reason.isBlank()) {
                throw new IllegalArgumentException("A rejection reason is required.");
            }
            assignment.setVerificationStatus("REJECTED");
            assignment.setStatus("REWORK");
            assignment.setRejectionReason(reason.trim());
        }
        Assignment saved = assignmentRepository.save(assignment);
        try {
            complaintClient.updateStatus(saved.getComplaintId(),
                    approved ? "CLOSED" : "REWORK", 0L, "ADMIN");
        } catch (Exception ignored) {
            throw new IllegalStateException("Verification saved, but complaint status could not be synchronized.");
        }
        sendNotification(saved.getUserId(), saved.getComplaintId(),
                approved
                        ? "Your complaint (ID: " + saved.getComplaintId() + ") was approved and closed."
                        : "Your complaint (ID: " + saved.getComplaintId()
                            + ") resolution was rejected: " + reason,
                approved ? "CLOSURE" : "REWORK");
        sendNotification(saved.getStaffId(), saved.getComplaintId(),
                approved
                        ? "Your resolution for complaint ID " + saved.getComplaintId()
                            + " was approved."
                        : "Your resolution for complaint ID " + saved.getComplaintId()
                            + " requires rework: " + reason,
                approved ? "APPROVED" : "REWORK");
        return saved;
    }

    // Notify complaint owner and assigned staff
    private void sendAssignmentNotifications(Assignment assignment) {

        String message = "Your complaint (ID: "
                + assignment.getComplaintId()
                + ") has been assigned to the "
                + assignment.getDepartment()
                + " department.";

        sendNotification(
                assignment.getUserId(),
                assignment.getComplaintId(),
                message,
                "ASSIGNMENT");

        // Avoid sending duplicate notification if IDs are equal
        if (assignment.getStaffId() != null
                && !assignment.getStaffId().equals(assignment.getUserId())) {

            sendNotification(
                    assignment.getStaffId(),
                    assignment.getComplaintId(),
                    "You have been assigned complaint ID "
                            + assignment.getComplaintId()
                            + " in the "
                            + assignment.getDepartment()
                            + " department.",
                    "ASSIGNMENT");
        }
    }

    // Send notification without failing the assignment operation
    private void sendNotification(
            Long userId,
            Long complaintId,
            String message,
            String type) {

        if (userId == null) {
            return;
        }

        try {

            NotificationRequest notification =
                    new NotificationRequest(
                            userId,
                            complaintId,
                            message,
                            type);

            notificationClient.createNotification(notification, "ADMIN");

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Notification Service call failed: " + e.getMessage(), e);
        }
    }

    private void sendRoleNotification(
            String recipientRole,
            Long complaintId,
            String message,
            String type) {

        try {
            NotificationRequest notification = new NotificationRequest(
                    null, recipientRole, complaintId, message, type);
            notificationClient.createNotification(notification, "ADMIN");
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Notification Service call failed: " + e.getMessage(), e);
        }
    }
}