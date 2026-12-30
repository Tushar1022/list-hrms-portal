package com.hrms.attendance;

import com.hrms.common.BaseRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttendanceRecordRepository extends BaseRepository<AttendanceRecord> {

    Optional<AttendanceRecord> findByEmployeeIdAndAttendanceDate(Long employeeId, LocalDate attendanceDate);

    List<AttendanceRecord> findByAttendanceDate(LocalDate attendanceDate);

    List<AttendanceRecord> findByAttendanceDateBetween(LocalDate from, LocalDate to);

    List<AttendanceRecord> findByEmployeeIdAndAttendanceDateBetween(Long employeeId, LocalDate from, LocalDate to);

    List<AttendanceRecord> findByEmployeeIdInAndAttendanceDateBetween(Collection<Long> employeeIds,
                                                                     LocalDate from, LocalDate to);

    List<AttendanceRecord> findByStatusAndAttendanceDateBetween(String status, LocalDate from, LocalDate to);

    long countByAttendanceDateAndStatus(LocalDate attendanceDate, String status);
}
