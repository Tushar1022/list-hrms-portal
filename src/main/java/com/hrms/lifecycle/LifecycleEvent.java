package com.hrms.lifecycle;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "lifecycle_events", indexes = @Index(name = "idx_lifecycle_event_employee", columnList = "employee_id"))
@Getter
@Setter
public class LifecycleEvent extends BaseEntity {

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "event_type", nullable = false, length = 40)
    private String eventType;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Column(name = "from_value", length = 200)
    private String fromValue;

    @Column(name = "to_value", length = 200)
    private String toValue;

    @Column(length = 1000)
    private String description;

    @Column(name = "document_ref", length = 255)
    private String documentRef;

    @Column(nullable = false, length = 40)
    private String status = "COMPLETED";
}
