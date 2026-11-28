package com.klu.service;

import java.util.List;

import com.klu.entity.Assignment;

public interface AssignmentService {

    Assignment createAssignment(Assignment assignment);

    List<Assignment> getAllAssignments();

    Assignment getAssignmentById(Long id);

    List<Assignment> getAssignmentsByComplaintId(Long complaintId);

    List<Assignment> getAssignmentsByStaffId(Long staffId);

    List<Assignment> getAssignmentsByDepartment(String department);

    List<Assignment> getAssignmentsByStatus(String status);

    Assignment getCurrentAssignmentByComplaintId(Long complaintId);

    Assignment updateAssignmentStatus(
            Long id, String status, String resolutionNote, String resolutionProofUrl, String actorRole);

    Assignment updateAssignment(Long id, Assignment assignment);

    void deleteAssignment(Long id);

    Assignment submitResolution(Long id, String resolutionNote, String evidencePath,
            String evidenceName, String evidenceType, Long evidenceSize);

    Assignment verifyResolution(Long id, boolean approved, String reason);
}