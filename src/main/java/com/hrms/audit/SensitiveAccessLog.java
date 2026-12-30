package com.hrms.audit;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "sensitive_access_logs", indexes = {
        @Index(name = "idx_sensitive_actor", columnList = "actor"),
        @Index(name = "idx_sensitive_created", columnList = "created_at")
})
@Getter
@Setter
public class SensitiveAccessLog extends BaseEntity {
    @Column(nullable = false, length = 120)
    private String actor;

    @Column(nullable = false, length = 80)
    private String fieldsAccessed;

    @Column(nullable = false, length = 80)
    private String entityType;

    @Column(name = "entity_id")
    private Long entityId;

    @Column(length = 500)
    private String reason;
}
