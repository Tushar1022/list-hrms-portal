package com.grampanchayat.erp.service;

import com.grampanchayat.erp.dto.response.DashboardResponse;

public interface DashboardService {
    DashboardResponse getResidentDashboard(Long userId);
    DashboardResponse getOfficialDashboard(Long officialId);
    DashboardResponse getAdminDashboard();
}