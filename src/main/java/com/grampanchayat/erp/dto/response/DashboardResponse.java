package com.grampanchayat.erp.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Setter
@Getter
public class DashboardResponse {
    // Getters and setters
    // Common fields
    private UserProfileResponse userProfile;
    private String name;
    private Long totalNotices;
    private Long totalBills;
    private BigDecimal totalPendingAmount;

    // Resident specific
    private Long pendingComplaints;
    private Long totalPayments;

    // Official specific
    private Long totalResidents;
    private Long pendingComplaintsCount;
    private Long totalGeneratedBills;

    // Admin specific
    private Long totalUsers;
    private Long totalOfficials;
    private Map<String, Long> userStats;

    // Recent activities
    private List<NoticeResponse> recentNotices;
    private List<BillResponse> recentBills;
    private List<ComplaintResponse> recentComplaints;

    // Default constructor
    public DashboardResponse() {}

}

