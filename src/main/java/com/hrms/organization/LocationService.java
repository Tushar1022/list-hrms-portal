package com.hrms.organization;

import org.springframework.stereotype.Service;

@Service
public class LocationService extends CodeMasterService<Location> {

    public LocationService(LocationRepository repository) {
        super(repository, Location.class, "Location");
    }

    @Override
    protected String codeOf(Location entity) {
        return entity.getCode();
    }
}
