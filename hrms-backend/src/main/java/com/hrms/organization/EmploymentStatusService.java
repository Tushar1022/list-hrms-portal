package com.hrms.organization;

import org.springframework.stereotype.Service;

@Service
public class EmploymentStatusService extends CodeMasterService<EmploymentStatus> {

    public EmploymentStatusService(EmploymentStatusRepository repository) {
        super(repository, EmploymentStatus.class, "EmploymentStatus");
    }

    @Override
    protected String codeOf(EmploymentStatus entity) {
        return entity.getCode();
    }
}
