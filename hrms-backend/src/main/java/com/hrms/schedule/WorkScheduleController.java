package com.hrms.schedule;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/schedule/work-schedules")
public class WorkScheduleController extends CrudController<WorkSchedule> {

    private static final Set<String> RESERVED = Set.of("search", "page", "size", "sortBy", "sortDir",
            "activeOnly", "dateField", "fromDate", "toDate");

    private final WorkScheduleService workScheduleService;

    public WorkScheduleController(WorkScheduleService service) {
        super(service);
        this.workScheduleService = service;
    }

    @Override
    @GetMapping
    @RequirePermission("SCHEDULE.VIEW.TEAM")
    public ApiResponse<PageResponse<WorkSchedule>> list(@RequestParam MultiValueMap<String, String> params) {
        Map<String, String> filters = new HashMap<>();
        params.forEach((key, values) -> {
            if (!RESERVED.contains(key) && values != null && !values.isEmpty()) {
                filters.put(key, values.get(0));
            }
        });
        Boolean activeOnly = params.containsKey("activeOnly")
                ? Boolean.valueOf(params.getFirst("activeOnly")) : null;
        return ApiResponse.ok(workScheduleService.listScoped(
                params.getFirst("search"), filters, activeOnly, params.getFirst("dateField"),
                parseDate(params.getFirst("fromDate")), parseDate(params.getFirst("toDate")),
                parseInt(params.getFirst("page"), 0), parseInt(params.getFirst("size"), 25),
                params.getFirst("sortBy"), params.getFirst("sortDir")));
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission("SCHEDULE.VIEW.TEAM")
    public ApiResponse<WorkSchedule> get(@PathVariable Long id) {
        return ApiResponse.ok(workScheduleService.getScoped(id));
    }

    @Override
    @PostMapping
    @RequirePermission("SCHEDULE.MANAGE")
    public ApiResponse<WorkSchedule> create(@Valid @RequestBody WorkSchedule entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("SCHEDULE.MANAGE")
    public ApiResponse<WorkSchedule> update(@PathVariable Long id, @RequestBody WorkSchedule entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("SCHEDULE.MANAGE")
    public ApiResponse<WorkSchedule> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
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
