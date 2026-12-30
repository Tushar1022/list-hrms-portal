package com.hrms.schedule;

import com.hrms.common.BaseRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShiftAssignmentRepository extends BaseRepository<ShiftAssignment> {

    List<ShiftAssignment> findByEmployeeId(Long employeeId);

    List<ShiftAssignment> findByEmployeeIdIn(Collection<Long> employeeIds);

    List<ShiftAssignment> findByEmployeeIdAndStatus(Long employeeId, String status);

    List<ShiftAssignment> findByStatus(String status);

    Optional<ShiftAssignment> findFirstByEmployeeIdAndStatusOrderByEffectiveDateDescIdDesc(Long employeeId,
                                                                                          String status);
}
