package com.hrms.document;

import com.hrms.common.ApiResponse;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/documents/letter-requests")
public class LetterRequestController {

    private final LetterRequestService service;

    public LetterRequestController(LetterRequestService service) {
        this.service = service;
    }

    @GetMapping
    @RequirePermission("DOCUMENT.LETTER.REQUEST")
    public ApiResponse<PageResponse<Map<String, Object>>> list(@RequestParam(defaultValue = "0") int page,
                                                               @RequestParam(defaultValue = "25") int size,
                                                               @RequestParam(required = false) String search,
                                                               @RequestParam(required = false) String status,
                                                               @RequestParam(required = false) Long employeeId,
                                                               @RequestParam(required = false) String sortBy,
                                                               @RequestParam(required = false) String sortDir) {
        return ApiResponse.ok(service.list(search, status, employeeId, page, size, sortBy, sortDir));
    }

    @GetMapping("/{id}")
    @RequirePermission("DOCUMENT.LETTER.REQUEST")
    public ApiResponse<LetterRequest> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @PostMapping
    @RequirePermission("DOCUMENT.LETTER.REQUEST")
    public ApiResponse<LetterRequest> create(@RequestBody LetterRequest request) {
        return ApiResponse.ok("Letter request submitted", service.create(request));
    }

    @PostMapping("/{id}/decide")
    @RequirePermission("DOCUMENT.LETTER.APPROVE")
    public ApiResponse<LetterRequest> decide(@PathVariable Long id, @RequestBody DecisionRequest request) {
        return ApiResponse.ok("Decision recorded", service.decide(id, request.getDecision(), request.getComments()));
    }

    @PostMapping("/{id}/generate")
    @RequirePermission("DOCUMENT.TEMPLATE.MANAGE")
    public ApiResponse<LetterRequest> generate(@PathVariable Long id) {
        return ApiResponse.ok("Letter generated", service.generate(id));
    }

    @Getter
    @Setter
    public static class DecisionRequest {
        private String decision;
        private String comments;
    }
}
