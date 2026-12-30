package com.hrms.exitmanagement;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface ExitRequestRepository extends BaseRepository<ExitRequest> {
    List<ExitRequest> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
    List<ExitRequest> findByEmployeeIdInOrderByCreatedAtDesc(Iterable<Long> employeeIds);
    List<ExitRequest> findByStatusOrderByCreatedAtDesc(String status);
}
