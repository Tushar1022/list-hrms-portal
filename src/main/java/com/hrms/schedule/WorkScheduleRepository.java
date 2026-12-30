package com.hrms.schedule;

import com.hrms.common.BaseRepository;

import java.util.Collection;
import java.util.List;

public interface WorkScheduleRepository extends BaseRepository<WorkSchedule> {

    List<WorkSchedule> findByEmployeeId(Long employeeId);

    List<WorkSchedule> findByEmployeeIdIn(Collection<Long> employeeIds);

    List<WorkSchedule> findByShiftId(Long shiftId);
}
