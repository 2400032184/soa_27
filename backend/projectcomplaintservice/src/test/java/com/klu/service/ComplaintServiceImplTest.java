package com.klu.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.klu.entity.Complaint;
import com.klu.repository.ComplaintRepository;

@ExtendWith(MockitoExtension.class)
class ComplaintServiceImplTest {

    @Mock
    private ComplaintRepository repository;

    private ComplaintServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ComplaintServiceImpl(repository);
    }

    @Test
    void createResetsIdAndInitializesStatusAndTimestamps() {
        Complaint request = complaint();
        request.setId(99L);
        when(repository.save(any(Complaint.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Complaint saved = service.createComplaint(request);

        assertNull(saved.getId());
        assertEquals("OPEN", saved.getStatus());
        assertNotNull(saved.getCreatedAt());
        assertEquals(saved.getCreatedAt(), saved.getUpdatedAt());
        verify(repository).save(request);
    }

    @Test
    void updateStatusReturnsNullWhenComplaintDoesNotExist() {
        when(repository.findById(404L)).thenReturn(Optional.empty());

        assertNull(service.updateComplaintStatus(404L, "IN_PROGRESS"));

        verify(repository, never()).save(any(Complaint.class));
    }

    @Test
    void updateChangesEditableFieldsButPreservesEvidence() {
        Complaint existing = complaint();
        existing.setId(7L);
        existing.setOriginalEvidencePath("test-only-path");
        Complaint update = complaint();
        update.setTitle("Updated title");
        update.setImageUrl("/new-image");
        when(repository.findById(7L)).thenReturn(Optional.of(existing));
        when(repository.save(existing)).thenReturn(existing);

        Complaint saved = service.updateComplaint(7L, update);

        assertEquals("Updated title", saved.getTitle());
        assertEquals("/new-image", saved.getImageUrl());
        assertEquals("test-only-path", saved.getOriginalEvidencePath());
        assertNotNull(saved.getUpdatedAt());
    }

    @Test
    void repositoryQueriesAreDelegated() {
        List<Complaint> expected = List.of(complaint());
        when(repository.findByUserId(12L)).thenReturn(expected);
        when(repository.findByStatus("OPEN")).thenReturn(expected);
        when(repository.findByCategory("Maintenance")).thenReturn(expected);

        assertEquals(expected, service.getComplaintsByUserId(12L));
        assertEquals(expected, service.getComplaintsByStatus("OPEN"));
        assertEquals(expected, service.getComplaintsByCategory("Maintenance"));
    }

    @Test
    void deleteOnlyDeletesExistingComplaint() {
        when(repository.existsById(7L)).thenReturn(true);
        when(repository.existsById(8L)).thenReturn(false);

        service.deleteComplaint(7L);
        service.deleteComplaint(8L);

        verify(repository).deleteById(7L);
        verify(repository, never()).deleteById(8L);
    }

    private Complaint complaint() {
        Complaint complaint = new Complaint();
        complaint.setUserId(12L);
        complaint.setTitle("Water leak");
        complaint.setDescription("Leak near entrance");
        complaint.setCategory("Maintenance");
        complaint.setPriority("MEDIUM");
        return complaint;
    }
}
