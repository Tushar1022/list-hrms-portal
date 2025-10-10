package com.grampanchayat.erp.service;

import com.grampanchayat.erp.dto.request.ComplaintRequest;
import com.grampanchayat.erp.entity.Complaint;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ComplaintService {
    Complaint createComplaint(ComplaintRequest request, Long userId);
    Complaint updateComplaintStatus(Long complaintId, String status, Long updatedBy);
    Complaint assignComplaint(Long complaintId, Long officialId);
    Complaint getComplaintById(Long complaintId);
    List<Complaint> getComplaintsByUser(Long userId);
    Page<Complaint> getAllComplaints(Pageable pageable);
    List<Complaint> getComplaintsByStatus(String status);
    List<Complaint> getComplaintsAssignedToOfficial(Long officialId);
    Long getPendingComplaintsCount();
    Long getPendingComplaintsCountByUser(Long userId);
}