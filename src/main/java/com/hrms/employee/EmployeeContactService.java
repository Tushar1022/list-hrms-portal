package com.hrms.employee;

import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.security.DataScopeHelper;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class EmployeeContactService {

    private final EmployeeContactRepository contactRepository;
    private final EmployeeRepository employeeRepository;
    private final DataScopeHelper dataScopeHelper;
    private final AuditService auditService;

    public EmployeeContactService(EmployeeContactRepository contactRepository,
                                  EmployeeRepository employeeRepository,
                                  DataScopeHelper dataScopeHelper,
                                  AuditService auditService) {
        this.contactRepository = contactRepository;
        this.employeeRepository = employeeRepository;
        this.dataScopeHelper = dataScopeHelper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<EmployeeContact> get(Long employeeId) {
        verifyAccess(employeeId);
        return contactRepository.findByEmployeeId(employeeId).stream()
                .filter(EmployeeContact::isActive)
                .sorted(Comparator.comparing(EmployeeContact::getId).reversed())
                .toList();
    }

    @Transactional
    public List<EmployeeContact> save(Long employeeId, List<EmployeeContact> contacts) {
        verifyAccess(employeeId);
        if (contacts == null || contacts.isEmpty()) {
            throw new BusinessException("Contact details are required");
        }
        for (EmployeeContact existing : contactRepository.findByEmployeeId(employeeId)) {
            existing.setActive(false);
            contactRepository.save(existing);
        }
        List<EmployeeContact> saved = new ArrayList<>();
        for (EmployeeContact contact : contacts) {
            if (contact == null || contact.getContactName() == null || contact.getContactName().isBlank()) {
                throw new BusinessException("Contact name is required");
            }
            contact.setId(null);
            contact.setEmployeeId(employeeId);
            contact.setActive(true);
            saved.add(contactRepository.save(contact));
        }
        auditService.logCurrent("UPDATE", "EMPLOYEE_CONTACT", employeeId,
                "Updated contact details for employee #" + employeeId);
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
