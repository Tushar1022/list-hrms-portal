package com.hrms.organization;

import com.hrms.common.ApiResponse;
import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import com.hrms.security.RequirePermission;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/organization")
public class ReportingStructureController {

    private final TeamRepository teamRepository;
    private final EmployeeRepository employeeRepository;

    public ReportingStructureController(TeamRepository teamRepository, EmployeeRepository employeeRepository) {
        this.teamRepository = teamRepository;
        this.employeeRepository = employeeRepository;
    }

    @GetMapping("/reporting-structure")
    @RequirePermission({"ORG.MASTER.VIEW"})
    public ApiResponse<Map<String, Object>> reportingStructure() {
        List<Team> teams = teamRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .filter(Team::isActive).toList();
        List<Map<String, Object>> links = employeeRepository.findAll().stream()
                .filter(Employee::isActive)
                .map(this::toLink).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("teams", teams);
        result.put("employees", links);
        return ApiResponse.ok(result);
    }

    private Map<String, Object> toLink(Employee employee) {
        Map<String, Object> link = new LinkedHashMap<>();
        link.put("employeeId", employee.getId());
        link.put("employeeCode", employee.getEmployeeCode());
        link.put("fullName", employee.getFullName());
        link.put("reportingManagerId", employee.getReportingManagerId());
        link.put("departmentId", employee.getDepartmentId());
        link.put("designationId", employee.getDesignationId());
        link.put("teamId", employee.getTeamId());
        link.put("locationId", employee.getLocationId());
        link.put("employmentStatus", employee.getEmploymentStatus());
        return link;
    }
}
