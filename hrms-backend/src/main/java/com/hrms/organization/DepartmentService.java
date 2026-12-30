package com.hrms.organization;

import org.springframework.stereotype.Service;

@Service
public class DepartmentService extends CodeMasterService<Department> {

    public DepartmentService(DepartmentRepository repository) {
        super(repository, Department.class, "Department");
    }

    @Override
    protected String codeOf(Department entity) {
        return entity.getCode();
    }
}
