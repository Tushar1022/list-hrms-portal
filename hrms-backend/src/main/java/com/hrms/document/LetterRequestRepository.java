package com.hrms.document;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface LetterRequestRepository extends BaseRepository<LetterRequest> {
    List<LetterRequest> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
    List<LetterRequest> findByEmployeeIdInOrderByCreatedAtDesc(Iterable<Long> employeeIds);
}
