package com.hrms.attendance;

import com.hrms.common.BaseRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RegularizationRequestRepository extends BaseRepository<RegularizationRequest> {

    List<RegularizationRequest> findByEmployeeId(Long employeeId);

    Optional<RegularizationRequest> findByEmployeeIdAndAttendanceDateAndStatus(Long employeeId,
                                                                              LocalDate attendanceDate,
                                                                              String status);

    List<RegularizationRequest> findByEmployeeIdIn(Collection<Long> employeeIds);

    List<RegularizationRequest> findByStatus(String status);

    List<RegularizationRequest> findByEmployeeIdInAndStatus(Collection<Long> employeeIds, String status);
}
