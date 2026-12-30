package com.hrms.employee;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
public class EmploymentRecordService {

    private final EmploymentRecordRepository recordRepository;
    private final EmployeeRepository employeeRepository;
    private final DataScopeHelper dataScopeHelper;
    private final AuditService auditService;

    public EmploymentRecordService(EmploymentRecordRepository recordRepository,
                                   EmployeeRepository employeeRepository,
                                   DataScopeHelper dataScopeHelper,
                                   AuditService auditService) {
        this.recordRepository = recordRepository;
        this.employeeRepository = employeeRepository;
        this.dataScopeHelper = dataScopeHelper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<EmploymentRecord> get(Long employeeId) {
        verifyAccess(employeeId);
        return recordRepository.findByEmployeeId(employeeId).stream()
                .sorted(Comparator.comparing(EmploymentRecord::getId).reversed())
                .toList();
    }

    @Transactional
    public EmploymentRecord create(Long employeeId, EmploymentRecord record) {
        verifyAccess(employeeId);
        if (record == null) {
            throw new BusinessException("Employment record is required");
        }
        record.setId(null);
        record.setEmployeeId(employeeId);
        if (record.getEffectiveDate() == null) {
            record.setEffectiveDate(LocalDate.now());
        }
        if (record.getChangeType() == null || record.getChangeType().isBlank()) {
            record.setChangeType("UPDATE");
        }
        EmploymentRecord saved = recordRepository.save(record);
        auditService.logCurrent("CREATE", "EMPLOYMENT_RECORD", saved.getId(),
                "Created " + saved.getChangeType() + " employment record for employee #" + employeeId);
        return saved;
    }

    private void verifyAccess(Long employeeId) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee", employeeId);
        }
        UserPrincipal principal = UserDetailsServiceImpl.current();
        if (!employeeId.equals(principal.getEmployeeId())) {
            dataScopeHelper.verifyEmployeeAccess("EMPLOYEE.VIEW.OWN", employeeId);
        }
    }
}
