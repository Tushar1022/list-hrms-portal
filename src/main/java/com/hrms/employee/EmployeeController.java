package com.hrms.employee;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/employees")
public class EmployeeController {

    private static final Set<String> RESERVED = Set.of("search", "page", "size", "sortBy", "sortDir",
            "activeOnly", "dateField", "fromDate", "toDate");

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping
    @RequirePermission("EMPLOYEE.VIEW.OWN")
    public ApiResponse<PageResponse<Map<String, Object>>> list(@RequestParam MultiValueMap<String, String> params) {
        return ApiResponse.ok(employeeService.listView(
                params.getFirst("search"), filters(params), activeOnly(params),
                params.getFirst("dateField"), parseDate(params.getFirst("fromDate")),
                parseDate(params.getFirst("toDate")),
                parseInt(params.getFirst("page"), 0), parseInt(params.getFirst("size"), 25),
                params.getFirst("sortBy"), params.getFirst("sortDir")));
    }

    @GetMapping("/directory")
    @RequirePermission("EMPLOYEE.VIEW.OWN")
    public ApiResponse<PageResponse<Map<String, Object>>> directory(@RequestParam MultiValueMap<String, String> params) {
        return ApiResponse.ok(employeeService.getDirectory(
                params.getFirst("search"), filters(params), activeOnly(params),
                parseInt(params.getFirst("page"), 0), parseInt(params.getFirst("size"), 25),
                params.getFirst("sortBy"), params.getFirst("sortDir")));
    }

    @GetMapping("/export")
    @RequirePermission("EMPLOYEE.VIEW.OWN")
    public ResponseEntity<byte[]> export(@RequestParam MultiValueMap<String, String> params) {
        return employeeService.exportCsv(
                params.getFirst("search"), filters(params), activeOnly(params),
                params.getFirst("dateField"), parseDate(params.getFirst("fromDate")),
                parseDate(params.getFirst("toDate")));
    }

    @GetMapping("/{id}")
    @RequirePermission("EMPLOYEE.VIEW.OWN")
    public ApiResponse<Map<String, Object>> get(@PathVariable Long id) {
        return ApiResponse.ok(employeeService.getView(id));
    }

    @GetMapping("/{id}/reports")
    @RequirePermission("EMPLOYEE.VIEW.OWN")
    public ApiResponse<List<Map<String, Object>>> reports(@PathVariable Long id) {
        return ApiResponse.ok(employeeService.directReports(id));
    }

    @PostMapping
    @RequirePermission("EMPLOYEE.CREATE")
    public ApiResponse<Employee> create(@Valid @RequestBody Employee employee) {
        return ApiResponse.ok("Created successfully", employeeService.create(employee));
    }

    @PutMapping("/{id}")
    @RequirePermission("EMPLOYEE.UPDATE")
    public ApiResponse<Employee> update(@PathVariable Long id, @RequestBody Employee patch) {
        return ApiResponse.ok("Updated successfully", employeeService.update(id, patch));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("EMPLOYEE.DEACTIVATE")
    public ApiResponse<Employee> deactivate(@PathVariable Long id) {
        return ApiResponse.ok("Deactivated successfully", employeeService.deactivate(id));
    }

    @PostMapping("/bulk-import")
    @RequirePermission("EMPLOYEE.CREATE")
    public ApiResponse<Map<String, Object>> bulkImport(@RequestBody List<Map<String, Object>> rows) {
        return ApiResponse.ok("Bulk import completed", employeeService.bulkImport(rows));
    }

    @PostMapping("/{id}/manager")
    @RequirePermission("EMPLOYEE.UPDATE")
    public ApiResponse<Employee> assignManager(@PathVariable Long id,
                                               @Valid @RequestBody ManagerUpdateRequest request) {
        return ApiResponse.ok("Reporting manager updated", employeeService.changeManager(id, request.getReportingManagerId()));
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

    @Getter
    @Setter
    public static class ManagerUpdateRequest {
        @NotNull(message = "reportingManagerId is required")
        private Long reportingManagerId;
    }
}
