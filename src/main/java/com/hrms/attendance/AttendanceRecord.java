package com.hrms.attendance;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "attendance_records", uniqueConstraints = {
        @UniqueConstraint(name = "uk_attendance_employee_date", columnNames = {"employee_id", "attendance_date"})
}, indexes = {
        @Index(name = "idx_attendance_record_date", columnList = "attendance_date"),
        @Index(name = "idx_attendance_record_status", columnList = "status")
})
@Getter
@Setter
public class AttendanceRecord extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "attendance_date", nullable = false)
    private LocalDate attendanceDate;

    private LocalDateTime checkIn;

    private LocalDateTime checkOut;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "work_hours", precision = 6, scale = 2)
    private BigDecimal workHours;

    @Column(name = "late_minutes")
    private int lateMinutes;

    @Column(name = "early_departure_minutes")
    private int earlyDepartureMinutes;

    @Column(length = 20)
    private String source;

    @Column(length = 500)
    private String remarks;
}
