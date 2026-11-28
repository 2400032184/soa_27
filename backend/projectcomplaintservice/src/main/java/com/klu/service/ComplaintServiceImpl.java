package com.klu.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.klu.entity.Complaint;
import com.klu.repository.ComplaintRepository;

@Service
public class ComplaintServiceImpl implements ComplaintService {

    private final ComplaintRepository complaintRepository;

    public ComplaintServiceImpl(ComplaintRepository complaintRepository) {
        this.complaintRepository = complaintRepository;
    }

    @Override
    public Complaint createComplaint(Complaint complaint) {

        complaint.setId(null);
        complaint.setStatus("OPEN");

        LocalDateTime now = LocalDateTime.now();

        complaint.setCreatedAt(now);
        complaint.setUpdatedAt(now);

        return complaintRepository.save(complaint);
    }

    @Override
    public List<Complaint> getAllComplaints() {

        return complaintRepository.findAll();
    }

    @Override
    public Complaint getComplaintById(Long id) {

        return complaintRepository.findById(id).orElse(null);
    }

    @Override
    public List<Complaint> getComplaintsByUserId(Long userId) {

        return complaintRepository.findByUserId(userId);
    }

    @Override
    public List<Complaint> getComplaintsByStatus(String status) {

        return complaintRepository.findByStatus(status);
    }

    @Override
    public List<Complaint> getComplaintsByCategory(String category) {

        return complaintRepository.findByCategory(category);
    }

    @Override
    public Complaint updateComplaintStatus(Long id, String status) {

        Complaint complaint = getComplaintById(id);

        if (complaint == null) {
            return null;
        }

        complaint.setStatus(status);
        complaint.setUpdatedAt(LocalDateTime.now());

        return complaintRepository.save(complaint);
    }

    @Override
    public Complaint updateComplaint(Long id, Complaint updatedComplaint) {

        Complaint complaint = getComplaintById(id);

        if (complaint == null) {
            return null;
        }

        complaint.setTitle(updatedComplaint.getTitle());
        complaint.setDescription(updatedComplaint.getDescription());
        complaint.setCategory(updatedComplaint.getCategory());
        complaint.setPriority(updatedComplaint.getPriority());
        if (updatedComplaint.getImageUrl() != null) {
            complaint.setImageUrl(updatedComplaint.getImageUrl());
        }
        complaint.setUpdatedAt(LocalDateTime.now());

        return complaintRepository.save(complaint);
    }

    @Override
    public void deleteComplaint(Long id) {

        if (complaintRepository.existsById(id)) {
            complaintRepository.deleteById(id);
        }
    }
}