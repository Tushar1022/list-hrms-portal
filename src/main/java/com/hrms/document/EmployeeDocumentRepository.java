package com.hrms.document;

import com.hrms.common.BaseRepository;

import java.time.LocalDate;
import java.util.List;

public interface EmployeeDocumentRepository extends BaseRepository<EmployeeDocument> {
    List<EmployeeDocument> findByEmployeeIdAndActiveTrueOrderByCreatedAtDesc(Long employeeId);
    List<EmployeeDocument> findByActiveTrueAndExpiryDateBetweenOrderByExpiryDateAsc(LocalDate from, LocalDate to);
    List<EmployeeDocument> findByActiveTrueAndExpiryDateBeforeOrderByExpiryDateAsc(LocalDate date);
}
