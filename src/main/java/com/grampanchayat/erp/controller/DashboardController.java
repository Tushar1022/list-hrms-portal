package com.grampanchayat.erp.controller;

import com.grampanchayat.erp.dto.response.ApiResponse;
import com.grampanchayat.erp.dto.response.DashboardResponse;
import com.grampanchayat.erp.service.DashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
@CrossOrigin(origins = "*", maxAge = 3600)
public class DashboardController {

    @Autowired
    private DashboardService dashboardService;

    @GetMapping("/resident")
    @PreAuthorize("hasRole('RESIDENT')")
    public ResponseEntity<DashboardResponse> getResidentDashboard(@RequestParam Long userId) {
        DashboardResponse response = dashboardService.getResidentDashboard(userId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/official")
    @PreAuthorize("hasRole('OFFICIAL')")
    public ResponseEntity<DashboardResponse> getOfficialDashboard(@RequestParam Long officialId) {
        DashboardResponse response = dashboardService.getOfficialDashboard(officialId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DashboardResponse> getAdminDashboard() {
        DashboardResponse response = dashboardService.getAdminDashboard();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/stats/overview")
    public ResponseEntity<ApiResponse> getOverviewStats() {
        // This endpoint can be used by all roles to get basic statistics
        var stats = new Object() {
            public final String message = "System overview statistics";
            public final String version = "1.0.0";
            public final String status = "Active";
        };

        return ResponseEntity.ok(ApiResponse.success("System overview", stats));
    }
}