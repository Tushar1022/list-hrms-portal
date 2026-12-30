package com.hrms.attendance;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "attendance_policies", indexes = @Index(name = "idx_attendance_policy_active", columnList = "active"))
@Getter
@Setter
public class AttendancePolicy extends BaseEntity {

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "shift_start_time", length = 10)
    private String shiftStartTime = "09:00";

    @Column(name = "shift_end_time", length = 10)
    private String shiftEndTime = "18:00";

    @Column(name = "grace_minutes")
    private int graceMinutes;

    @Column(name = "min_work_hours", precision = 6, scale = 2)
    private BigDecimal minWorkHours;

    @Column(name = "weekly_off_days", length = 60)
    private String weeklyOffDays = "SATURDAY,SUNDAY";
}
