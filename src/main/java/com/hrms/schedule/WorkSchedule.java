package com.hrms.schedule;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "work_schedules", indexes = {
        @Index(name = "idx_work_schedule_employee", columnList = "employee_id, effective_from"),
        @Index(name = "idx_work_schedule_shift", columnList = "shift_id"),
        @Index(name = "idx_work_schedule_location", columnList = "location_id")
})
@Getter
@Setter
public class WorkSchedule extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "shift_id", nullable = false)
    private Long shiftId;

    @Column(nullable = false, length = 30)
    private String pattern = "FIVE_DAYS";

    @Column(name = "weekly_off_days", length = 60)
    private String weeklyOffDays = "SATURDAY,SUNDAY";

    @Column(name = "location_id")
    private Long locationId;
}
