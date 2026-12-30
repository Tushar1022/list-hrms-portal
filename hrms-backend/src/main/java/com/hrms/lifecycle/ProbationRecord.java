package com.hrms.lifecycle;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "probation_records", indexes = @Index(name = "idx_probation_record_employee", columnList = "employee_id"))
@Getter
@Setter
public class ProbationRecord extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "review_date")
    private LocalDate reviewDate;

    @Column(nullable = false, length = 30)
    private String status = "ON_TRACK";

    @Column(name = "reviewer_comments", length = 1000)
    private String reviewerComments;

    @Column(name = "extension_months")
    private Integer extensionMonths;

    @Column(name = "confirmed_on")
    private LocalDate confirmedOn;
}
