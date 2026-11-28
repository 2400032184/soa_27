package com.klu.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Column;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "complaints")
public class Complaint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    private String title;

    private String description;

    private String category;

    private String priority;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Column(columnDefinition = "TEXT")
    private String imageUrl;

    @Column(columnDefinition = "TEXT")
    private String resolutionNote;

    @Column(columnDefinition = "TEXT")
    private String resolutionProofUrl;

    @Column(columnDefinition = "TEXT")
    private String originalEvidencePath;
    private String originalEvidenceName;
    private String originalEvidenceType;
    private Long originalEvidenceSize;

    public Complaint() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getResolutionNote() { return resolutionNote; }
    public void setResolutionNote(String resolutionNote) { this.resolutionNote = resolutionNote; }
    public String getResolutionProofUrl() { return resolutionProofUrl; }
    public void setResolutionProofUrl(String resolutionProofUrl) { this.resolutionProofUrl = resolutionProofUrl; }
    @JsonIgnore
    public String getOriginalEvidencePath() { return originalEvidencePath; }
    public void setOriginalEvidencePath(String originalEvidencePath) { this.originalEvidencePath = originalEvidencePath; }
    public String getOriginalEvidenceName() { return originalEvidenceName; }
    public void setOriginalEvidenceName(String originalEvidenceName) { this.originalEvidenceName = originalEvidenceName; }
    public String getOriginalEvidenceType() { return originalEvidenceType; }
    public void setOriginalEvidenceType(String originalEvidenceType) { this.originalEvidenceType = originalEvidenceType; }
    public Long getOriginalEvidenceSize() { return originalEvidenceSize; }
    public void setOriginalEvidenceSize(Long originalEvidenceSize) { this.originalEvidenceSize = originalEvidenceSize; }
}