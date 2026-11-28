package com.klu.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import java.util.List;
import java.util.Map;

@FeignClient(name = "projectassignmentservice")
public interface AssignmentClient {

    @GetMapping("/assignments/complaint/{complaintId}/staff/{staffId}")
    Object getStaffAssignment(
            @PathVariable("complaintId") Long complaintId,
            @PathVariable("staffId") Long staffId,
            @RequestHeader("X-User-Id") Long requesterId,
            @RequestHeader("X-User-Role") String role);

    @GetMapping("/assignments/complaint/{complaintId}")
    List<Map<String, Object>> getAssignmentsByComplaint(
            @PathVariable("complaintId") Long complaintId,
            @RequestHeader("X-User-Role") String role);
}