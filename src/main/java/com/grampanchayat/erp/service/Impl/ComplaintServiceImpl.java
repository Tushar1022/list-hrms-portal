package com.grampanchayat.erp.service.Impl;

import com.grampanchayat.erp.dto.request.ComplaintRequest;
import com.grampanchayat.erp.entity.*;
import com.grampanchayat.erp.repository.ComplaintCategoryRepository;
import com.grampanchayat.erp.repository.ComplaintRepository;
import com.grampanchayat.erp.repository.UserRepository;
import com.grampanchayat.erp.service.ComplaintService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

@Service
public class ComplaintServiceImpl implements ComplaintService {

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private ComplaintCategoryRepository complaintCategoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Override
    public Complaint createComplaint(ComplaintRequest request, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        ComplaintCategory category = complaintCategoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new RuntimeException("Complaint category not found"));

        Complaint complaint = new Complaint();
        complaint.setComplaintNumber(generateComplaintNumber());
        complaint.setUser(user);
        complaint.setCategory(category);
        complaint.setTitle(request.getTitle());
        complaint.setDescription(request.getDescription());
        complaint.setLocation(request.getLocation());

        if (request.getPriority() != null) {
            complaint.setPriority(ComplaintPriority.valueOf(request.getPriority().toUpperCase()));
        }

        complaint.setStatus(ComplaintStatus.OPEN);
        complaint.setCreatedAt(LocalDateTime.now());

        return complaintRepository.save(complaint);
    }

    @Override
    public Complaint updateComplaintStatus(Long complaintId, String status, Long updatedBy) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new RuntimeException("Complaint not found"));

        ComplaintStatus complaintStatus = ComplaintStatus.valueOf(status.toUpperCase());
        complaint.setStatus(complaintStatus);
        complaint.setUpdatedAt(LocalDateTime.now());

        if (complaintStatus == ComplaintStatus.RESOLVED || complaintStatus == ComplaintStatus.CLOSED) {
            complaint.setResolvedAt(LocalDateTime.now());
        }

        return complaintRepository.save(complaint);
    }

    @Override
    public Complaint assignComplaint(Long complaintId, Long officialId) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new RuntimeException("Complaint not found"));

        User official = userRepository.findById(officialId)
                .orElseThrow(() -> new RuntimeException("Official not found"));

        complaint.setAssignedTo(official);
        complaint.setStatus(ComplaintStatus.ASSIGNED);
        complaint.setUpdatedAt(LocalDateTime.now());

        return complaintRepository.save(complaint);
    }

    @Override
    public Complaint getComplaintById(Long complaintId) {
        return complaintRepository.findById(complaintId)
                .orElseThrow(() -> new RuntimeException("Complaint not found"));
    }

    @Override
    public List<Complaint> getComplaintsByUser(Long userId) {
        return complaintRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Override
    public Page<Complaint> getAllComplaints(Pageable pageable) {
        return complaintRepository.findAll(pageable);
    }

    @Override
    public List<Complaint> getComplaintsByStatus(String status) {
        ComplaintStatus complaintStatus = ComplaintStatus.valueOf(status.toUpperCase());
        return complaintRepository.findByStatus(complaintStatus);
    }

    @Override
    public List<Complaint> getComplaintsAssignedToOfficial(Long officialId) {
        return complaintRepository.findByAssignedToId(officialId); // ✅ corrected
    }

    @Override
    public Long getPendingComplaintsCount() {
        return complaintRepository.countByStatusIn(List.of(ComplaintStatus.OPEN)); // ✅ corrected
    }

    @Override
    public Long getPendingComplaintsCountByUser(Long userId) {
        return complaintRepository.countByUserIdAndStatusIn(userId, List.of(ComplaintStatus.OPEN)); // ✅ corrected
    }


    private String generateComplaintNumber() {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String random = String.valueOf(new Random().nextInt(1000));
        return "COMP-" + timestamp + "-" + random;
    }
}