package com.hrms.analytics;

import com.hrms.common.ApiResponse;
import com.hrms.security.RequirePermission;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/analytics")
@RequirePermission("REPORT.ANALYTICS.VIEW")
public class AnalyticsController {

    private final AnalyticsService service;

    public AnalyticsController(AnalyticsService service) {
        this.service = service;
    }

    @GetMapping("/headcount")
    @RequirePermission("REPORT.ANALYTICS.VIEW")
    public ApiResponse<Map<String, Object>> headcount() {
        return ApiResponse.ok(service.headcount());
    }

    @GetMapping("/leave")
    @RequirePermission("REPORT.ANALYTICS.VIEW")
    public ApiResponse<Map<String, Object>> leave() {
        return ApiResponse.ok(service.leave());
    }

    @GetMapping("/attendance")
    @RequirePermission("REPORT.ANALYTICS.VIEW")
    public ApiResponse<Map<String, Object>> attendance() {
        return ApiResponse.ok(service.attendance());
    }

    @GetMapping("/payroll")
    @RequirePermission("REPORT.ANALYTICS.VIEW")
    public ApiResponse<Map<String, Object>> payroll() {
        return ApiResponse.ok(service.payroll());
    }

    @GetMapping("/reimbursement")
    @RequirePermission("REPORT.ANALYTICS.VIEW")
    public ApiResponse<Map<String, Object>> reimbursement() {
        return ApiResponse.ok(service.reimbursement());
    }

    @GetMapping("/overview")
    @RequirePermission("REPORT.ANALYTICS.VIEW")
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(service.overview());
    }
}
