package com.hrms.request;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "request_types", indexes = {
        @Index(name = "idx_request_type_code", columnList = "code", unique = true),
        @Index(name = "idx_request_type_category", columnList = "category")
})
@Getter
@Setter
public class RequestType extends BaseEntity {

    @Column(nullable = false, unique = true, length = 60)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 80)
    private String category;

    @Column(length = 500)
    private String description;

    @Column(name = "requires_approval")
    private boolean requiresApproval = true;

    @Column(name = "sla_days")
    private int slaDays;
}
