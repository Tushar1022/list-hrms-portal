package com.hrms.security;

import com.hrms.employee.Employee;
import com.hrms.employee.EmployeeRepository;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class DataScopeHelper {

    private final EmployeeRepository employeeRepository;

    public DataScopeHelper(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    /** Returns null when scope is ALL (no restriction), otherwise the allowed employee IDs. */
    public Set<Long> allowedEmployeeIds(String permissionCode) {
        UserPrincipal principal = UserDetailsServiceImpl.current();
        DataScope scope = principal.dataScopeFor(permissionCode);
        if (scope == null) return Set.of();
        if (scope == DataScope.ALL) return null;
        if (principal.getEmployeeId() == null) return Set.of();

        Employee self = employeeRepository.findById(principal.getEmployeeId()).orElse(null);
        if (self == null) return Set.of(principal.getEmployeeId());

        return switch (scope) {
            case OWN -> Set.of(self.getId());
            case REPORTING_LINE -> reportingLine(self.getId());
            case DEPARTMENT -> self.getDepartmentId() == null
                    ? reportingLine(self.getId())
                    : employeeRepository.findByDepartmentId(self.getDepartmentId()).stream()
                    .map(Employee::getId).collect(Collectors.toSet());
            case LOCATION -> self.getLocationId() == null
                    ? reportingLine(self.getId())
                    : employeeRepository.findByLocationId(self.getLocationId()).stream()
                    .map(Employee::getId).collect(Collectors.toSet());
            case ALL -> null;
        };
    }

    public boolean canAccessEmployee(String permissionCode, Long employeeId) {
        Set<Long> allowed = allowedEmployeeIds(permissionCode);
        return allowed == null || (employeeId != null && allowed.contains(employeeId));
    }

    public void verifyEmployeeAccess(String permissionCode, Long employeeId) {
        if (!canAccessEmployee(permissionCode, employeeId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You do not have data-scope access to this employee record.");
        }
    }

    public Set<Long> reportingLine(Long rootManagerId) {
        Set<Long> result = new HashSet<>();
        result.add(rootManagerId);
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(rootManagerId);
        int depth = 0;
        while (!queue.isEmpty() && depth < 8) {
            int levelSize = queue.size();
            for (int i = 0; i < levelSize; i++) {
                for (Employee report : employeeRepository.findByReportingManagerId(queue.poll())) {
                    if (result.add(report.getId())) queue.add(report.getId());
                }
            }
            depth++;
        }
        return result;
    }

    public DataScope currentScope(String permissionCode) {
        return UserDetailsServiceImpl.current().dataScopeFor(permissionCode);
    }
}
