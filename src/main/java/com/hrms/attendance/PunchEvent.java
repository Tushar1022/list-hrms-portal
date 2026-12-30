package com.hrms.attendance;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "punch_events", indexes = {
        @Index(name = "idx_punch_event_employee_time", columnList = "employee_id, punch_time"),
        @Index(name = "idx_punch_event_time", columnList = "punch_time")
})
@Getter
@Setter
public class PunchEvent extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "punch_time", nullable = false)
    private LocalDateTime punchTime;

    @Column(name = "punch_type", nullable = false, length = 10)
    private String punchType;

    @Column(length = 20)
    private String source = "DEVICE";

    @Column(name = "device_id", length = 60)
    private String deviceId;
}
