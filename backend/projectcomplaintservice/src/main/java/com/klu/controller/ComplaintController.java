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

import com.klu.client.AssignmentClient;
import com.klu.client.NotificationClient;
import com.klu.dto.NotificationRequest;
import com.klu.entity.Complaint;
import com.klu.service.ComplaintService;

import feign.FeignException;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/complaints")
public class ComplaintController {

    private final ComplaintService complaintService;
    private final AssignmentClient assignmentClient;
    private final NotificationClient notificationClient;

    public ComplaintController(
            ComplaintService complaintService,
            AssignmentClient assignmentClient,
            NotificationClient notificationClient) {
        this.complaintService = complaintService;
        this.assignmentClient = assignmentClient;
        this.notificationClient = notificationClient;
    }

    // Create Complaint - USER only
    @PostMapping
    public ResponseEntity<?> createComplaint(
            @RequestBody Complaint complaint,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        if (!"USER".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("Only USER can create complaints.");
        }

        if (complaint.getTitle() == null
                || complaint.getTitle().isBlank()
                || complaint.getDescription() == null
                || complaint.getDescription().isBlank()
                || complaint.getCategory() == null
                || complaint.getCategory().isBlank()
                || complaint.getPriority() == null
                || complaint.getPriority().isBlank()) {

            return ResponseEntity.badRequest()
                    .body("Title, description, category and priority are required.");
        }

        complaint.setUserId(userId);
        Complaint saved = complaintService.createComplaint(complaint);
        try {
            notifyAdmins(saved);
        } catch (FeignException e) {
            return ResponseEntity.status(503).body(java.util.Map.of(
                    "message", "Complaint was created, but ADMIN notification delivery failed. Do not resubmit.",
                    "complaintId", saved.getId()));
        }

        return ResponseEntity.ok(saved);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> createComplaintMultipart(
            @RequestParam String title,
            @RequestParam String description,
            @RequestParam String category,
            @RequestParam String priority,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        if (!"USER".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403).body("Only USER can create complaints.");
        }
        if (title == null || title.isBlank() || description == null || description.isBlank()
                || category == null || category.isBlank() || priority == null || priority.isBlank()) {
            return ResponseEntity.badRequest().body("Title, description, category and priority are required.");
        }
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body("A supporting image is required.");
        }

        Complaint saved;
        try {
            String storedPath = storeComplaintEvidence(file);
            Complaint complaint = new Complaint();
            complaint.setTitle(title.trim());
            complaint.setDescription(description.trim());
            complaint.setCategory(category.trim());
            complaint.setPriority(priority.trim().toUpperCase());
            complaint.setUserId(userId);
            complaint.setOriginalEvidenceName(file.getOriginalFilename());
            complaint.setOriginalEvidenceType(file.getContentType());
            complaint.setOriginalEvidenceSize(file.getSize());
            complaint.setOriginalEvidencePath(storedPath);
            complaint.setImageUrl("/complaints/evidence-placeholder");
            saved = complaintService.createComplaint(complaint);
            saved.setImageUrl("/complaints/" + saved.getId() + "/evidence/original");
            saved = complaintService.updateComplaint(saved.getId(), saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Unable to store the supporting evidence.");
        }
        try {
            notifyAdmins(saved);
        } catch (FeignException e) {
            return ResponseEntity.status(503).body(java.util.Map.of(
                    "message", "Complaint was created, but ADMIN notification delivery failed. Do not resubmit.",
                    "complaintId", saved.getId()));
        }
        return ResponseEntity.ok(saved);
    }

    @GetMapping("/{id}/evidence/original")
    public ResponseEntity<?> getOriginalEvidence(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        Complaint complaint = complaintService.getComplaintById(id);
        if (complaint == null) return ResponseEntity.notFound().build();

        if (!("ADMIN".equalsIgnoreCase(role)
                || ("USER".equalsIgnoreCase(role) && complaint.getUserId() != null && complaint.getUserId().equals(userId))
                || "STAFF".equalsIgnoreCase(role))) {
            return ResponseEntity.status(403).body("Access denied.");
        }
        if ("STAFF".equalsIgnoreCase(role)) {
            try {
                assignmentClient.getStaffAssignment(id, userId, userId, role);
            } catch (FeignException e) {
                return ResponseEntity.status(403).body("This complaint is not assigned to you.");
            }
        }
        if (complaint.getOriginalEvidencePath() == null) {
            return ResponseEntity.notFound().build();
        }
        try {
            Path path = Paths.get(complaint.getOriginalEvidencePath());
            if (!Files.isRegularFile(path)) return ResponseEntity.notFound().build();
            Resource resource = new FileSystemResource(path);
            String contentType = complaint.getOriginalEvidenceType();
            if (contentType == null) contentType = Files.probeContentType(path);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + complaint.getOriginalEvidenceName() + "\"")
                    .contentType(contentType == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(contentType))
                    .body(resource);
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Unable to retrieve the supporting evidence.");
        }
    }

    // Get All Complaints - ADMIN only
    @GetMapping
    public ResponseEntity<?> getAllComplaints(
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("ADMIN access required.");
        }

        return ResponseEntity.ok(
                complaintService.getAllComplaints());
    }

    // Get My Complaints - USER only
    @GetMapping("/my")
    public ResponseEntity<?> getMyComplaints(
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        if (!"USER".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("Only USER can access their complaints here.");
        }

        return ResponseEntity.ok(
                complaintService.getComplaintsByUserId(userId));
    }

    // Get Complaint By ID
    @GetMapping("/{id}")
    public ResponseEntity<?> getComplaintById(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        Complaint complaint = complaintService.getComplaintById(id);

        if (complaint == null) {
            return ResponseEntity.notFound().build();
        }

        if ("ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.ok(complaint);
        }

        if ("USER".equalsIgnoreCase(role)) {

            if (complaint.getUserId() != null
                    && complaint.getUserId().equals(userId)) {
                return ResponseEntity.ok(complaint);
            }

            return ResponseEntity.status(403)
                    .body("You can only view your own complaints.");
        }

        if ("STAFF".equalsIgnoreCase(role)) {

            try {
                assignmentClient.getStaffAssignment(
                        id, userId, userId, role);

                return ResponseEntity.ok(complaint);

            } catch (FeignException.NotFound e) {

                return ResponseEntity.status(403)
                        .body("This complaint is not assigned to you.");

            } catch (FeignException e) {

                return ResponseEntity.status(503)
                        .body("Assignment Service is currently unavailable.");
            }
        }

        return ResponseEntity.status(403)
                .body("Access denied.");
    }

    // Get Complaints By User ID - ADMIN only
    @GetMapping("/user/{userId}")
    public ResponseEntity<?> getComplaintsByUserId(
            @PathVariable Long userId,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("ADMIN access required.");
        }

        return ResponseEntity.ok(
                complaintService.getComplaintsByUserId(userId));
    }

    // Get Complaints By Status - ADMIN only
    @GetMapping("/status/{status}")
    public ResponseEntity<?> getComplaintsByStatus(
            @PathVariable String status,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("ADMIN access required.");
        }

        return ResponseEntity.ok(
                complaintService.getComplaintsByStatus(
                        status.toUpperCase()));
    }

    // Get Complaints By Category - ADMIN only
    @GetMapping("/category/{category}")
    public ResponseEntity<?> getComplaintsByCategory(
            @PathVariable String category,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("ADMIN access required.");
        }

        return ResponseEntity.ok(
                complaintService.getComplaintsByCategory(category));
    }

    // Update Complaint Status - ADMIN or assigned STAFF
    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateComplaintStatus(
            @PathVariable Long id,
            @RequestParam String status,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-User-Role") String role) {

        Complaint complaint = complaintService.getComplaintById(id);

        if (complaint == null) {
            return ResponseEntity.notFound().build();
        }

        String newStatus = status.trim().toUpperCase();

        Set<String> allowedStatuses = Set.of(
                "OPEN",
                "ASSIGNED",
                "IN_PROGRESS",
                "RESOLVED",
                "REWORK",
                "CLOSED"
        );

        if (!allowedStatuses.contains(newStatus)) {
            return ResponseEntity.badRequest()
                    .body("Invalid status. Allowed values: OPEN, ASSIGNED, IN_PROGRESS, RESOLVED, REWORK, CLOSED.");
        }

        if ("ADMIN".equalsIgnoreCase(role)) {
            if ("CLOSED".equals(newStatus) && userId != null && userId != 0L) {
                try {
                    java.util.List<java.util.Map<String, Object>> assignments =
                            assignmentClient.getAssignmentsByComplaint(id, role);
                    java.util.Map<String, Object> current = assignments == null ? null :
                            assignments.stream()
                                    .filter(a -> a.get("assignedAt") != null)
                                    .max(java.util.Comparator.comparing(
                                            a -> String.valueOf(a.get("assignedAt"))))
                                    .orElse(assignments.isEmpty() ? null : assignments.get(assignments.size() - 1));
                    boolean approved = current != null
                            && "APPROVED".equalsIgnoreCase(
                                    String.valueOf(current.get("verificationStatus")))
                            && "CLOSED".equalsIgnoreCase(
                                    String.valueOf(current.get("status")));
                    if (!approved) {
                        return ResponseEntity.status(409).body("Resolution cannot be closed without ADMIN approval.");
                    }
                } catch (FeignException e) {
                    return ResponseEntity.status(409).body("Resolution must be verified before closing.");
                }
            }
            return ResponseEntity.ok(
                    complaintService.updateComplaintStatus(id, newStatus));
        }

        if ("STAFF".equalsIgnoreCase(role)) {

            if ("CLOSED".equals(newStatus)) {
                return ResponseEntity.status(403)
                        .body("STAFF cannot close complaints. ADMIN must close them.");
            }

            try {
                assignmentClient.getStaffAssignment(
                        id, userId, userId, role);

                return ResponseEntity.ok(
                        complaintService.updateComplaintStatus(id, newStatus));

            } catch (FeignException.NotFound e) {

                return ResponseEntity.status(403)
                        .body("You cannot update a complaint that is not assigned to you.");

            } catch (FeignException e) {

                return ResponseEntity.status(503)
                        .body("Assignment Service is currently unavailable.");
            }
        }

        return ResponseEntity.status(403)
                .body("Only ADMIN or the assigned STAFF can update complaint status.");
    }

    // Update Complaint Details - ADMIN only
    @PutMapping("/{id}")
    public ResponseEntity<?> updateComplaint(
            @PathVariable Long id,
            @RequestBody Complaint complaint,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("ADMIN access required.");
        }

        if (complaintService.getComplaintById(id) == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(
                complaintService.updateComplaint(id, complaint));
    }

    // Delete Complaint - ADMIN only
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteComplaint(
            @PathVariable Long id,
            @RequestHeader("X-User-Role") String role) {

        if (!"ADMIN".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403)
                    .body("ADMIN access required.");
        }

        Complaint complaint = complaintService.getComplaintById(id);
        if (complaint == null) {
            return ResponseEntity.notFound().build();
        }

        if (!"CLOSED".equalsIgnoreCase(complaint.getStatus())) {
            return ResponseEntity.status(409)
                    .body("Only CLOSED complaints can be deleted.");
        }

        complaintService.deleteComplaint(id);

        return ResponseEntity.ok(
                "Complaint deleted successfully.");
    }

    private String storeComplaintEvidence(MultipartFile file) throws Exception {
        String contentType = file.getContentType();
        Set<String> allowed = Set.of("image/jpeg", "image/png", "image/webp");
        if (contentType == null || !allowed.contains(contentType.toLowerCase())) {
            throw new IllegalArgumentException("Only JPG, PNG and WebP images are allowed.");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException("Supporting evidence must be 5 MB or smaller.");
        }
        Path directory = Paths.get(System.getProperty("user.home"),
                ".resolvenow", "complaint-evidence");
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

    private void notifyAdmins(Complaint complaint) {
        NotificationRequest notification = new NotificationRequest(
                null,
                "ADMIN",
                complaint.getId(),
                "New complaint submitted: " + complaint.getTitle()
                        + " (ID: " + complaint.getId() + ").",
                "NEW_COMPLAINT");
        notificationClient.createNotification(notification, "ADMIN");
    }
}