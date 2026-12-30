package com.hrms.employee;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "employees", uniqueConstraints = {
        @UniqueConstraint(name = "uk_employee_code", columnNames = "employee_code"),
        @UniqueConstraint(name = "uk_employee_work_email", columnNames = "work_email")
}, indexes = {
        @Index(name = "idx_employee_department", columnList = "department_id"),
        @Index(name = "idx_employee_manager", columnList = "reporting_manager_id"),
        @Index(name = "idx_employee_location", columnList = "location_id"),
        @Index(name = "idx_employee_status", columnList = "employment_status")
})
@Getter
@Setter
public class Employee extends BaseEntity {
    @Column(name = "employee_code", nullable = false, length = 40)
    private String employeeCode;

    @Column(nullable = false, length = 100)
    private String firstName;

    @Column(nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, length = 200)
    private String fullName;

    @Column(name = "work_email", nullable = false, length = 160)
    private String workEmail;

    @Column(length = 160)
    private String personalEmail;

    @Column(length = 30)
    private String mobile;

    private LocalDate dateOfBirth;

    @Column(length = 20)
    private String gender;

    @Column(length = 20)
    private String bloodGroup;

    @Column(length = 30)
    private String maritalStatus;

    @Column(length = 60)
    private String nationality;

    @Column(length = 40)
    private String panNumber;

    @Column(length = 40)
    private String aadhaarNumber;

    @Column(length = 100)
    private String bankName;

    @Column(length = 60)
    private String bankAccountNumber;

    @Column(length = 30)
    private String bankIfsc;

    @Column(nullable = false)
    private LocalDate joiningDate;

    private LocalDate confirmationDate;

    @Column(length = 40)
    private String employmentType = "FULL_TIME";

    @Column(name = "employment_status", length = 40)
    private String employmentStatus = "ACTIVE";

    @Column(name = "department_id")
    private Long departmentId;

    @Column(name = "designation_id")
    private Long designationId;

    @Column(name = "location_id")
    private Long locationId;

    @Column(name = "team_id")
    private Long teamId;

    @Column(name = "reporting_manager_id")
    private Long reportingManagerId;

    @Column(length = 40)
    private String extension;

    @Column(length = 255)
    private String photoPath;

    @Column(length = 255)
    private String address;
}
