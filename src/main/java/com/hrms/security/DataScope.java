package com.hrms.security;

public enum DataScope {
    OWN,
    REPORTING_LINE,
    DEPARTMENT,
    LOCATION,
    ALL;

    public boolean covers(DataScope required) {
        return this.ordinal() >= required.ordinal();
    }
}
