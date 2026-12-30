package com.hrms.request;

import com.hrms.common.BaseRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface HRRequestRepository extends BaseRepository<HRRequest> {
    List<HRRequest> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
    List<HRRequest> findByEmployeeIdInOrderByCreatedAtDesc(Collection<Long> employeeIds);
    List<HRRequest> findByStatusInOrderByCreatedAtAsc(Collection<String> statuses);
    List<HRRequest> findByStatusInAndEmployeeIdInOrderByCreatedAtAsc(Collection<String> statuses, Collection<Long> employeeIds);
    List<HRRequest> findByStatusNotInAndDueDateBefore(Collection<String> statuses, LocalDate dueDate);
}
