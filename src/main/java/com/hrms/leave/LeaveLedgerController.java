package com.hrms.leave;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/leave/ledger")
public class LeaveLedgerController {

    private static final Set<String> RESERVED = Set.of("search", "page", "size", "sortBy", "sortDir",
            "activeOnly", "dateField", "fromDate", "toDate");

    private final LeaveLedgerService leaveLedgerService;

    public LeaveLedgerController(LeaveLedgerService leaveLedgerService) {
        this.leaveLedgerService = leaveLedgerService;
    }

    @GetMapping
    @RequirePermission("LEAVE.POLICY.VIEW")
    public ApiResponse<PageResponse<LeaveLedger>> list(@RequestParam MultiValueMap<String, String> params) {
        Map<String, String> filters = new HashMap<>();
        params.forEach((key, values) -> {
            if (!RESERVED.contains(key) && values != null && !values.isEmpty()) {
                filters.put(key, values.get(0));
            }
        });
        Boolean activeOnly = params.containsKey("activeOnly")
                ? Boolean.valueOf(params.getFirst("activeOnly")) : null;
        return ApiResponse.ok(leaveLedgerService.list(params.getFirst("search"), filters, activeOnly,
                params.getFirst("dateField"), parseDate(params.getFirst("fromDate")),
                parseDate(params.getFirst("toDate")),
                parseInt(params.getFirst("page"), 0), parseInt(params.getFirst("size"), 25),
                params.getFirst("sortBy"), params.getFirst("sortDir")));
    }

    @GetMapping("/{id}")
    @RequirePermission("LEAVE.POLICY.VIEW")
    public ApiResponse<LeaveLedger> get(@PathVariable Long id) {
        return ApiResponse.ok(leaveLedgerService.get(id));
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
