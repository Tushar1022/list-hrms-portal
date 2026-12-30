package com.hrms.exitmanagement;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "exit_requests", indexes = {
        @Index(name = "idx_exit_employee", columnList = "employee_id"),
        @Index(name = "idx_exit_status", columnList = "status")
})
@Getter
@Setter
public class ExitRequest extends BaseEntity {
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;
    private LocalDate resignationDate;
    private LocalDate lastWorkingDate;
    @Column(length = 2000)
    private String reason;
    @Column(length = 40)
    private String status = "SUBMITTED";
    @Column(length = 1000)
    private String managerComments;
    @Column(length = 1000)
    private String hrComments;
}
