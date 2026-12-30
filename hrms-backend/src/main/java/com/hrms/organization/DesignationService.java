package com.hrms.organization;

import org.springframework.stereotype.Service;

@Service
public class DesignationService extends CodeMasterService<Designation> {

    public DesignationService(DesignationRepository repository) {
        super(repository, Designation.class, "Designation");
    }

    @Override
    protected String codeOf(Designation entity) {
        return entity.getCode();
    }
}
