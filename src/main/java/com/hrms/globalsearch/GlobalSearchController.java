package com.hrms.globalsearch;

import com.hrms.common.ApiResponse;
import com.hrms.security.RequirePermission;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/search")
@RequirePermission("GLOBAL.SEARCH")
public class GlobalSearchController {

    private final GlobalSearchService service;

    public GlobalSearchController(GlobalSearchService service) {
        this.service = service;
    }

    @GetMapping
    @RequirePermission("GLOBAL.SEARCH")
    public ApiResponse<List<Map<String, Object>>> search(@RequestParam(defaultValue = "") String q,
                                                        @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.ok(service.search(q, limit));
    }

    @GetMapping("/quick")
    @RequirePermission("GLOBAL.SEARCH")
    public ApiResponse<List<Map<String, Object>>> quick(@RequestParam(defaultValue = "") String q,
                                                       @RequestParam(defaultValue = "8") int limit) {
        return ApiResponse.ok(service.quick(q, limit));
    }

    @GetMapping("/calendar")
    @RequirePermission("GLOBAL.SEARCH")
    public ApiResponse<List<Map<String, Object>>> calendar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok(service.calendar(from, to));
    }
}
