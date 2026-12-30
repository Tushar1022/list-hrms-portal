package com.hrms.leave;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface LeaveTypeRepository extends BaseRepository<LeaveType> {

    Optional<LeaveType> findByCode(String code);

    Optional<LeaveType> findByCodeIgnoreCase(String code);
}
