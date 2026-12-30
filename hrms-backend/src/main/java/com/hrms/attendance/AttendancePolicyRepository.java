package com.hrms.attendance;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface AttendancePolicyRepository extends BaseRepository<AttendancePolicy> {

    Optional<AttendancePolicy> findFirstByActiveTrueOrderByIdAsc();
}
