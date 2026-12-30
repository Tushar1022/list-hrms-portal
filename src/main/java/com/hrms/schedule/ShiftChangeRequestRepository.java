package com.hrms.schedule;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface ShiftChangeRequestRepository extends BaseRepository<ShiftChangeRequest> {

    List<ShiftChangeRequest> findByEmployeeId(Long employeeId);

    List<ShiftChangeRequest> findByEmployeeIdAndStatus(Long employeeId, String status);

    List<ShiftChangeRequest> findByStatus(String status);
}
