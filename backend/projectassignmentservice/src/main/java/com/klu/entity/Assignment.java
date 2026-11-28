package com.klu.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
public class Assignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long complaintId;

    private Long userId;

    private String department;

    private Long staffId;

    private LocalDateTime assignedAt;

    private String status;

    private String note;
    private String estimatedResolution;

    @jakarta.persistence.Column(columnDefinition = "TEXT")
    private String resolutionNote;

    @jakarta.persistence.Column(columnDefinition = "TEXT")
    private String resolutionProofUrl;

    @jakarta.persistence.Column(columnDefinition = "TEXT")
    private String resolutionEvidencePath;
    private String resolutionEvidenceName;
    private String resolutionEvidenceType;
    private Long resolutionEvidenceSize;
    private String verificationStatus;
    private String rejectionReason;

    public Assignment() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getComplaintId() { return complaintId; }
    public void setComplaintId(Long complaintId) { this.complaintId = complaintId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public Long getStaffId() { return staffId; }
    public void setStaffId(Long staffId) { this.staffId = staffId; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(LocalDateTime assignedAt) { this.assignedAt = assignedAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getEstimatedResolution() { return estimatedResolution; }
    public void setEstimatedResolution(String estimatedResolution) { this.estimatedResolution = estimatedResolution; }
    public String getResolutionNote() { return resolutionNote; }
    public void setResolutionNote(String resolutionNote) { this.resolutionNote = resolutionNote; }
    public String getResolutionProofUrl() { return resolutionProofUrl; }
    public void setResolutionProofUrl(String resolutionProofUrl) { this.resolutionProofUrl = resolutionProofUrl; }
    @JsonIgnore
    public String getResolutionEvidencePath() { return resolutionEvidencePath; }
    public void setResolutionEvidencePath(String resolutionEvidencePath) { this.resolutionEvidencePath = resolutionEvidencePath; }
    public String getResolutionEvidenceName() { return resolutionEvidenceName; }
    public void setResolutionEvidenceName(String resolutionEvidenceName) { this.resolutionEvidenceName = resolutionEvidenceName; }
    public String getResolutionEvidenceType() { return resolutionEvidenceType; }
    public void setResolutionEvidenceType(String resolutionEvidenceType) { this.resolutionEvidenceType = resolutionEvidenceType; }
    public Long getResolutionEvidenceSize() { return resolutionEvidenceSize; }
    public void setResolutionEvidenceSize(Long resolutionEvidenceSize) { this.resolutionEvidenceSize = resolutionEvidenceSize; }
    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
}