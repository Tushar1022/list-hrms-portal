package com.hrms.employee;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "employee_contacts", indexes = @Index(name = "idx_contact_employee", columnList = "employee_id"))
@Getter
@Setter
public class EmployeeContact extends BaseEntity {
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(length = 120)
    private String contactName;

    @Column(length = 40)
    private String relationship;

    @Column(length = 30)
    private String phone;

    @Column(length = 30)
    private String alternatePhone;

    @Column(length = 255)
    private String address;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String state;

    @Column(length = 20)
    private String pincode;
}
