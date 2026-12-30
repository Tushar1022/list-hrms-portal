package com.hrms.common;

import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public abstract class CrudController<E extends BaseEntity> {

    private static final Set<String> RESERVED = Set.of("search", "page", "size", "sortBy", "sortDir",
            "activeOnly", "dateField", "fromDate", "toDate");

    protected final CrudService<E> service;

    protected CrudController(CrudService<E> service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageResponse<E>> list(@RequestParam MultiValueMap<String, String> params) {
        int page = parseInt(params.getFirst("page"), 0);
        int size = parseInt(params.getFirst("size"), 25);
        String sortBy = params.getFirst("sortBy");
        String sortDir = params.getFirst("sortDir");
        String search = params.getFirst("search");
        Boolean activeOnly = params.containsKey("activeOnly")
                ? Boolean.valueOf(params.getFirst("activeOnly")) : null;
        String dateField = params.getFirst("dateField");
        LocalDate fromDate = parseDate(params.getFirst("fromDate"));
        LocalDate toDate = parseDate(params.getFirst("toDate"));
        Map<String, String> filters = new HashMap<>();
        params.forEach((key, values) -> {
            if (!RESERVED.contains(key) && values != null && !values.isEmpty()) {
                filters.put(key, values.get(0));
            }
        });
        return ApiResponse.ok(service.list(search, filters, activeOnly, dateField, fromDate, toDate,
                page, size, sortBy, sortDir));
    }

    @GetMapping("/{id}")
    public ApiResponse<E> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @PostMapping
    public ApiResponse<E> create(@Valid @RequestBody E entity) {
        return ApiResponse.ok("Created successfully", service.create(entity));
    }

    @PutMapping("/{id}")
    public ApiResponse<E> update(@PathVariable Long id, @RequestBody E entity) {
        return ApiResponse.ok("Updated successfully", service.update(id, entity));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<E> deactivate(@PathVariable Long id) {
        return ApiResponse.ok("Deactivated successfully", service.deactivate(id));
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
