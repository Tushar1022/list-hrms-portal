package com.hrms.employee;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hrms.common.ApiResponse;
import com.hrms.security.RequirePermission;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employees/{employeeId}/contact")
public class EmployeeContactController {

    private final EmployeeContactService contactService;
    private final ObjectMapper objectMapper;

    public EmployeeContactController(EmployeeContactService contactService, ObjectMapper objectMapper) {
        this.contactService = contactService;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    @RequirePermission("EMPLOYEE.VIEW.OWN")
    public ApiResponse<List<EmployeeContact>> get(@PathVariable Long employeeId) {
        return ApiResponse.ok(contactService.get(employeeId));
    }

    @PutMapping
    @RequirePermission("EMPLOYEE.UPDATE")
    public ApiResponse<List<EmployeeContact>> save(@PathVariable Long employeeId,
                                                   @RequestBody JsonNode body) {
        List<EmployeeContact> contacts;
        try {
            if (body.isArray()) {
                contacts = objectMapper.convertValue(body, new TypeReference<List<EmployeeContact>>() {
                });
            } else {
                contacts = List.of(objectMapper.treeToValue(body, EmployeeContact.class));
            }
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid contact payload", ex);
        }
        return ApiResponse.ok("Updated successfully", contactService.save(employeeId, contacts));
    }
}
