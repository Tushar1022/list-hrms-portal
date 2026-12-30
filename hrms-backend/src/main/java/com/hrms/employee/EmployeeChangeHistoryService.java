package com.hrms.employee;

import com.hrms.common.ResourceNotFoundException;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class EmployeeChangeHistoryService {

    private final EmployeeChangeHistoryRepository historyRepository;
    private final EmployeeRepository employeeRepository;
    private final DataScopeHelper dataScopeHelper;

    public EmployeeChangeHistoryService(EmployeeChangeHistoryRepository historyRepository,
                                        EmployeeRepository employeeRepository,
                                        DataScopeHelper dataScopeHelper) {
        this.historyRepository = historyRepository;
        this.employeeRepository = employeeRepository;
        this.dataScopeHelper = dataScopeHelper;
    }

    @Transactional(readOnly = true)
    public List<EmployeeChangeHistory> get(Long employeeId) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee", employeeId);
        }
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (!employeeId.equals(principal.getEmployeeId())) {
            dataScopeHelper.verifyEmployeeAccess("EMPLOYEE.VIEW.OWN", employeeId);
        }
        return historyRepository.findByEmployeeId(employeeId).stream()
                .sorted(Comparator.comparing(EmployeeChangeHistory::getId).reversed())
                .toList();
    }
}
