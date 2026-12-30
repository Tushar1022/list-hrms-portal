package com.hrms.leave;

import com.hrms.common.BaseRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface LeaveRequestRepository extends BaseRepository<LeaveRequest> {

    List<LeaveRequest> findByEmployeeIdOrderByStartDateDesc(Long employeeId);

    List<LeaveRequest> findByEmployeeIdAndStatus(Long employeeId, String status);

    List<LeaveRequest> findByEmployeeIdAndStartDateLessThanEqualAndEndDateGreaterThanEqualAndStatusIn(
            Long employeeId, LocalDate endDate, LocalDate startDate, Collection<String> statuses);

    List<LeaveRequest> findByStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Collection<String> statuses, LocalDate endDate, LocalDate startDate);

    List<LeaveRequest> findByEmployeeIdInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Collection<Long> employeeIds, LocalDate endDate, LocalDate startDate);

    List<LeaveRequest> findByLeaveTypeId(Long leaveTypeId);

    List<LeaveRequest> findByStatus(String status);
}
