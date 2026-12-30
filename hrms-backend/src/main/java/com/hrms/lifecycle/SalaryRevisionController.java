package com.hrms.lifecycle;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/lifecycle/salary-revisions")
public class SalaryRevisionController {

    private static final Set<String> RESERVED = Set.of("search", "page", "size", "sortBy", "sortDir",
            "activeOnly", "dateField", "fromDate", "toDate");

    private final SalaryRevisionService revisionService;

    public SalaryRevisionController(SalaryRevisionService revisionService) {
        this.revisionService = revisionService;
    }

    @GetMapping
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT", "PAYROLL.VIEW.ALL", "EMPLOYEE.VIEW.SENSITIVE"})
    public ApiResponse<PageResponse<Map<String, Object>>> list(@RequestParam MultiValueMap<String, String> params) {
        return ApiResponse.ok(revisionService.listView(
                params.getFirst("search"), filters(params), activeOnly(params),
                params.getFirst("dateField"), parseDate(params.getFirst("fromDate")),
                parseDate(params.getFirst("toDate")),
                parseInt(params.getFirst("page"), 0), parseInt(params.getFirst("size"), 25),
                params.getFirst("sortBy"), params.getFirst("sortDir")));
    }

    @GetMapping("/{id}")
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT", "PAYROLL.VIEW.ALL", "EMPLOYEE.VIEW.SENSITIVE"})
    public ApiResponse<Map<String, Object>> get(@PathVariable Long id) {
        return ApiResponse.ok(revisionService.getView(id));
    }

    @GetMapping("/employee/{employeeId}")
    @RequirePermission({"LIFECYCLE.VIEW.DEPARTMENT", "PAYROLL.VIEW.ALL", "EMPLOYEE.VIEW.SENSITIVE"})
    public ApiResponse<List<Map<String, Object>>> byEmployee(@PathVariable Long employeeId) {
        return ApiResponse.ok(revisionService.getByEmployee(employeeId));
    }

    @PostMapping
    @RequirePermission({"LIFECYCLE.MANAGE"})
    public ApiResponse<SalaryRevision> create(@RequestBody SalaryRevision revision) {
        return ApiResponse.ok("Created successfully", revisionService.create(revision));
    }

    @PutMapping("/{id}")
    @RequirePermission({"LIFECYCLE.MANAGE"})
    public ApiResponse<SalaryRevision> update(@PathVariable Long id, @RequestBody SalaryRevision patch) {
        return ApiResponse.ok("Updated successfully", revisionService.update(id, patch));
    }

    @DeleteMapping("/{id}")
    @RequirePermission({"LIFECYCLE.MANAGE"})
    public ApiResponse<SalaryRevision> deactivate(@PathVariable Long id) {
        return ApiResponse.ok("Deactivated successfully", revisionService.deactivate(id));
    }

    private static Map<String, String> filters(MultiValueMap<String, String> params) {
        Map<String, String> filters = new HashMap<>();
        params.forEach((key, values) -> {
            if (!RESERVED.contains(key) && values != null && !values.isEmpty()) {
                filters.put(key, values.get(0));
            }
        });
        return filters;
    }

    private static Boolean activeOnly(MultiValueMap<String, String> params) {
        return params.containsKey("activeOnly") ? Boolean.valueOf(params.getFirst("activeOnly")) : null;
    }

    private static int parseInt(String value, int fallback) {
        try {
            return value == null ? fallback : Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static LocalDate parseDate(String value) {
        try {
            return value == null || value.isBlank() ? null : LocalDate.parse(value);
        } catch (Exception ex) {
            return null;
        }
    }
}
