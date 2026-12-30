package com.hrms.leave;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface LeaveBalanceRepository extends BaseRepository<LeaveBalance> {

    Optional<LeaveBalance> findByEmployeeIdAndLeaveTypeIdAndYear(Long employeeId, Long leaveTypeId, int year);

    List<LeaveBalance> findByEmployeeIdAndYear(Long employeeId, int year);

    List<LeaveBalance> findByYear(int year);

    List<LeaveBalance> findByEmployeeId(Long employeeId);
}
