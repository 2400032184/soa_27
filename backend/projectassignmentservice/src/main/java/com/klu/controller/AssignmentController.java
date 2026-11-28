package com.klu.controller;

import java.util.List;
import java.util.Set;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.klu.entity.Assignment;
import com.klu.service.AssignmentService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/assignments")
public class AssignmentController {

    private final AssignmentService assignmentService;

    public AssignmentController(AssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    // Create Assignment - ADMIN only
    @PostMapping
    public ResponseEntity<?> createAssignment(
            @RequestBody Assignment assignment,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("Only ADMIN can assign complaints.");
        }

        if (assignment.getComplaintId() == null
                || assignment.getUserId() == null
                || assignment.getDepartment() == null
                || assignment.getDepartment().isBlank()
                || assignment.getStaffId() == null) {

            return ResponseEntity.badRequest()
                    .body("Complaint ID, User ID, Department and Staff ID are required.");
        }

        return ResponseEntity.ok(
                assignmentService.createAssignment(assignment));
    }

    // Get All Assignments - ADMIN only
    @GetMapping
    public ResponseEntity<?> getAllAssignments(
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("ADMIN access required.");
        }

        return ResponseEntity.ok(
                assignmentService.getAllAssignments());
    }

    // Get My Assignments - STAFF only
    @GetMapping("/my")
    public ResponseEntity<?> getMyAssignments(
            @RequestHeader("X-User-Id") Long staffId,
            @RequestHeader("X-User-Role") String role) {

        if (!"STAFF".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("Only STAFF can access their assignments.");
        }

        return ResponseEntity.ok(
                assignmentService.getAssignmentsByStaffId(staffId));
    }

    // Get Assignment By ID - ADMIN or assigned STAFF
    @GetMapping("/{id}")
    public ResponseEntity<?> getAssignmentById(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        Assignment assignment =
                assignmentService.getAssignmentById(id);

        if (assignment == null) {
            return ResponseEntity.notFound().build();
        }

        if ("ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.ok(assignment);
        }

        if ("STAFF".equalsIgnoreCase(role)
                && assignment.getStaffId() != null
                && assignment.getStaffId().equals(userId)) {

            return ResponseEntity.ok(assignment);
        }

        return ResponseEntity.status(403)
                .body("Access denied. You are not assigned to this complaint.");
    }

    // Get assignments by complaint for ADMIN, the owner, or assigned STAFF.
    @GetMapping("/complaint/{complaintId}")
    public ResponseEntity<?> getAssignmentsByComplaintId(
            @PathVariable Long complaintId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        List<Assignment> assignments =
                assignmentService.getAssignmentsByComplaintId(complaintId);

        if ("ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.ok(assignments);
        }

        if (!"USER".equalsIgnoreCase(role)
                && !"STAFF".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("Access denied.");
        }

        List<Assignment> visibleAssignments = assignments.stream()
                .filter(assignment -> "USER".equalsIgnoreCase(role)
                        ? userId.equals(assignment.getUserId())
                        : userId.equals(assignment.getStaffId()))
                .toList();

        if (!assignments.isEmpty() && visibleAssignments.isEmpty()) {
            return ResponseEntity.status(403)
                    .body("Access denied.");
        }

        return ResponseEntity.ok(visibleAssignments);
    }

    // Get Assignments By Staff - ADMIN only
    @GetMapping("/staff/{staffId}")
    public ResponseEntity<?> getAssignmentsByStaffId(
            @PathVariable Long staffId,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("ADMIN access required.");
        }

        return ResponseEntity.ok(
                assignmentService.getAssignmentsByStaffId(staffId));
    }

    // Get Assignments By Department - ADMIN only
    @GetMapping("/department/{department}")
    public ResponseEntity<?> getAssignmentsByDepartment(
            @PathVariable String department,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("ADMIN access required.");
        }

        return ResponseEntity.ok(
                assignmentService.getAssignmentsByDepartment(department));
    }

    // Get Assignments By Status - ADMIN only
    @GetMapping("/status/{status}")
    public ResponseEntity<?> getAssignmentsByStatus(
            @PathVariable String status,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("ADMIN access required.");
        }

        return ResponseEntity.ok(
                assignmentService.getAssignmentsByStatus(
                        status.trim().toUpperCase()));
    }

    // Verify Staff Assignment - ADMIN or the same assigned STAFF
    @GetMapping("/complaint/{complaintId}/staff/{staffId}")
    public ResponseEntity<?> getStaffAssignment(
            @PathVariable Long complaintId,
            @PathVariable Long staffId,
            @RequestHeader("X-User-Id") Long requesterId,
            @RequestHeader("X-User-Role") String role) {

        boolean authorized =
                "ADMIN".equalsIgnoreCase(role)
                || ("STAFF".equalsIgnoreCase(role)
                && staffId.equals(requesterId));

        if (!authorized) {
            return ResponseEntity.status(403)
                    .body("Access denied.");
        }

        Assignment assignment =
                assignmentService.getCurrentAssignmentByComplaintId(
                        complaintId);

        if (assignment == null
                || assignment.getStaffId() == null
                || !assignment.getStaffId().equals(staffId)) {

            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(assignment);
    }

    @PostMapping(value = "/{id}/resolution", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> submitResolution(
            @PathVariable Long id,
            @RequestParam String resolutionNote,
            @RequestPart("file") MultipartFile file,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        Assignment assignment = assignmentService.getAssignmentById(id);
        if (assignment == null) return ResponseEntity.notFound().build();
        if (!"STAFF".equalsIgnoreCase(role)
                || assignment.getStaffId() == null
                || !assignment.getStaffId().equals(userId)) {
            return ResponseEntity.status(403).body("Only the assigned STAFF can submit resolution evidence.");
        }
        if (!"IN_PROGRESS".equalsIgnoreCase(assignment.getStatus())
                && !"REWORK".equalsIgnoreCase(assignment.getStatus())) {
            return ResponseEntity.status(409).body("Resolution evidence can only be submitted while IN_PROGRESS or REWORK.");
        }
        if (resolutionNote == null || resolutionNote.isBlank()) {
            return ResponseEntity.badRequest().body("Resolution notes are required.");
        }
        try {
            String evidencePath = storeResolutionEvidence(file);
            Assignment saved = assignmentService.submitResolution(
                    id, resolutionNote.trim(), evidencePath,
                    file.getOriginalFilename(), file.getContentType(), file.getSize());
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (IllegalStateException e) {
            return ResponseEntity.status(502).body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Unable to store resolution evidence.");
        }
    }

    @PutMapping("/{id}/verify")
    public ResponseEntity<?> verifyResolution(
            @PathVariable Long id,
            @RequestParam boolean approved,
            @RequestParam(required = false, defaultValue = "") String reason,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403).body("Only ADMIN can verify resolutions.");
        }
        try {
            Assignment assignment = assignmentService.verifyResolution(id, approved, reason);
            if (assignment == null) return ResponseEntity.notFound().build();
            return ResponseEntity.ok(assignment);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (IllegalStateException e) {
            return ResponseEntity.status(409).body(e.getMessage());
        }
    }

    @GetMapping("/{id}/evidence/resolution")
    public ResponseEntity<?> getResolutionEvidence(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        Assignment assignment = assignmentService.getAssignmentById(id);
        if (assignment == null) return ResponseEntity.notFound().build();
        if (!("ADMIN".equalsIgnoreCase(role)
                || ("STAFF".equalsIgnoreCase(role) && assignment.getStaffId() != null
                    && assignment.getStaffId().equals(userId))
                || ("USER".equalsIgnoreCase(role) && assignment.getUserId() != null
                    && assignment.getUserId().equals(userId)))) {
            return ResponseEntity.status(403).body("Access denied.");
        }
        if (assignment.getResolutionEvidencePath() == null) {
            return ResponseEntity.notFound().build();
        }
        try {
            Path path = Paths.get(assignment.getResolutionEvidencePath());
            if (!Files.isRegularFile(path)) return ResponseEntity.notFound().build();
            Resource resource = new FileSystemResource(path);
            String contentType = assignment.getResolutionEvidenceType();
            if (contentType == null) contentType = Files.probeContentType(path);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "inline; filename=\"" + assignment.getResolutionEvidenceName() + "\"")
                    .contentType(contentType == null
                            ? MediaType.APPLICATION_OCTET_STREAM
                            : MediaType.parseMediaType(contentType))
                    .body(resource);
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Unable to retrieve resolution evidence.");
        }
    }

    // Update Assignment Status - ADMIN or assigned STAFF
    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateAssignmentStatus(
            @PathVariable Long id,
            @RequestParam String status,
            @RequestParam(required = false, defaultValue = "") String resolutionNote,
            @RequestParam(required = false, defaultValue = "") String resolutionProofUrl,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        Assignment assignment =
                assignmentService.getAssignmentById(id);

        if (assignment == null) {
            return ResponseEntity.notFound().build();
        }

        String newStatus = status.trim().toUpperCase();

        Set<String> allowedStatuses = Set.of(
                "ASSIGNED",
                "IN_PROGRESS",
                "RESOLVED",
                "REWORK",
                "CLOSED"
        );

        if (!allowedStatuses.contains(newStatus)) {
            return ResponseEntity.badRequest()
                    .body("Invalid status. Allowed values: ASSIGNED, IN_PROGRESS, RESOLVED, REWORK, CLOSED.");
        }

        if ("ADMIN".equalsIgnoreCase(role)) {
            if ("CLOSED".equals(newStatus)
                    && (!"RESOLVED".equalsIgnoreCase(assignment.getStatus())
                    || !"APPROVED".equalsIgnoreCase(assignment.getVerificationStatus()))) {
                return ResponseEntity.status(409)
                        .body("Resolution evidence must be approved before the complaint can be CLOSED.");
            }
            return ResponseEntity.ok(
                    assignmentService.updateAssignmentStatus(
                            id, newStatus, resolutionNote, resolutionProofUrl, role));
        }

        if ("STAFF".equalsIgnoreCase(role)
                && assignment.getStaffId() != null
                && assignment.getStaffId().equals(userId)) {

            if ("CLOSED".equals(newStatus)) {
                return ResponseEntity.status(403)
                        .body("STAFF cannot close assignments. ADMIN must close them.");
            }

            return ResponseEntity.ok(
                    assignmentService.updateAssignmentStatus(
                            id, newStatus, resolutionNote, resolutionProofUrl, role));
        }

        return ResponseEntity.status(403)
                .body("Only ADMIN or the assigned STAFF can update assignment status.");
    }

    // Update / Reassign Assignment - ADMIN only
    @PutMapping("/{id}")
    public ResponseEntity<?> updateAssignment(
            @PathVariable Long id,
            @RequestBody Assignment updatedAssignment,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("Only ADMIN can update assignments.");
        }

        if (assignmentService.getAssignmentById(id) == null) {
            return ResponseEntity.notFound().build();
        }

        if (updatedAssignment.getDepartment() == null
                || updatedAssignment.getDepartment().isBlank()
                || updatedAssignment.getStaffId() == null) {

            return ResponseEntity.badRequest()
                    .body("Department and Staff ID are required.");
        }

        return ResponseEntity.ok(
                assignmentService.updateAssignment(
                        id, updatedAssignment));
    }

    // Delete Assignment - ADMIN only
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteAssignment(
            @PathVariable Long id,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("ADMIN access required.");
        }

        if (assignmentService.getAssignmentById(id) == null) {
            return ResponseEntity.notFound().build();
        }

        assignmentService.deleteAssignment(id);

        return ResponseEntity.ok(
                "Assignment deleted successfully.");
    }

    private String storeResolutionEvidence(MultipartFile file) throws Exception {
        String contentType = file.getContentType();
        Set<String> allowed = Set.of("image/jpeg", "image/png", "image/webp");
        if (contentType == null || !allowed.contains(contentType.toLowerCase())) {
            throw new IllegalArgumentException("Only JPG, PNG and WebP resolution images are allowed.");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException("Resolution evidence must be 5 MB or smaller.");
        }
        Path directory = Paths.get(System.getProperty("user.home"),
                ".resolvenow", "resolution-evidence");
        Files.createDirectories(directory);
        String extension = switch (contentType.toLowerCase()) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
        Path target = directory.resolve(UUID.randomUUID() + extension);
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        return target.toAbsolutePath().normalize().toString();
    }
}