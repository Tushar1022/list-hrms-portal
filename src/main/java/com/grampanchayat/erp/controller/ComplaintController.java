package com.grampanchayat.erp.controller;

import com.grampanchayat.erp.dto.request.ComplaintRequest;
import com.grampanchayat.erp.dto.response.ApiResponse;
import com.grampanchayat.erp.entity.Complaint;
import com.grampanchayat.erp.entity.ComplaintCategory;
import com.grampanchayat.erp.repository.ComplaintCategoryRepository;
import com.grampanchayat.erp.service.ComplaintService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/complaints")
@CrossOrigin(origins = "*", maxAge = 3600)
public class ComplaintController {

    @Autowired
    private ComplaintService complaintService;

    @Autowired
    private ComplaintCategoryRepository complaintCategoryRepository;

    @PostMapping
    public ResponseEntity<Complaint> createComplaint(@RequestBody ComplaintRequest request,
                                                     @RequestParam Long userId) {
        Complaint complaint = complaintService.createComplaint(request, userId);
        return ResponseEntity.ok(complaint);
    }

    @GetMapping("/my-complaints")
    public ResponseEntity<List<Complaint>> getUserComplaints(@RequestParam Long userId) {
        List<Complaint> complaints = complaintService.getComplaintsByUser(userId);
        return ResponseEntity.ok(complaints);
    }

    @GetMapping
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<Page<Complaint>> getAllComplaints(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Complaint> complaints = complaintService.getAllComplaints(pageable);
        return ResponseEntity.ok(complaints);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Complaint> getComplaintById(@PathVariable Long id) {
        Complaint complaint = complaintService.getComplaintById(id);
        return ResponseEntity.ok(complaint);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<Complaint> updateComplaintStatus(@PathVariable Long id,
                                                           @RequestParam String status,
                                                           @RequestParam Long updatedBy) {
        Complaint complaint = complaintService.updateComplaintStatus(id, status, updatedBy);
        return ResponseEntity.ok(complaint);
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<Complaint> assignComplaint(@PathVariable Long id,
                                                     @RequestParam Long officialId) {
        Complaint complaint = complaintService.assignComplaint(id, officialId);
        return ResponseEntity.ok(complaint);
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<Complaint>> getComplaintsByStatus(@PathVariable String status) {
        List<Complaint> complaints = complaintService.getComplaintsByStatus(status);
        return ResponseEntity.ok(complaints);
    }

    @GetMapping("/assigned/{officialId}")
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<List<Complaint>> getComplaintsAssignedToOfficial(@PathVariable Long officialId) {
        List<Complaint> complaints = complaintService.getComplaintsAssignedToOfficial(officialId);
        return ResponseEntity.ok(complaints);
    }

    @GetMapping("/categories")
    public ResponseEntity<List<ComplaintCategory>> getComplaintCategories() {
        List<ComplaintCategory> categories = complaintCategoryRepository.findByIsActiveTrue();
        return ResponseEntity.ok(categories);
    }

    @GetMapping("/stats/pending")
    public ResponseEntity<ApiResponse> getPendingComplaintsCount() {
        Long pendingCount = complaintService.getPendingComplaintsCount();
        return ResponseEntity.ok(ApiResponse.success("Pending complaints count", pendingCount));
    }

    @GetMapping("/user/{userId}/stats")
    public ResponseEntity<ApiResponse> getUserComplaintStats(@PathVariable Long userId) {
        Long pendingCount = complaintService.getPendingComplaintsCountByUser(userId);
        return ResponseEntity.ok(ApiResponse.success("User complaint statistics", pendingCount));
    }
}