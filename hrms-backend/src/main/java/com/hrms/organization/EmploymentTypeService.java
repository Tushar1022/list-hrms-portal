package com.hrms.organization;

import org.springframework.stereotype.Service;

@Service
public class EmploymentTypeService extends CodeMasterService<EmploymentType> {

    public EmploymentTypeService(EmploymentTypeRepository repository) {
        super(repository, EmploymentType.class, "EmploymentType");
    }

    @Override
    protected String codeOf(EmploymentType entity) {
        return entity.getCode();
    }
}
