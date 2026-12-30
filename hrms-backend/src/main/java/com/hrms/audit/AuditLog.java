package com.hrms.audit;

import com.hrms.common.BaseEntity;
import com.hrms.rbac.UserAccount;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "audit_logs", indexes = {
        @Index(name = "idx_audit_actor", columnList = "actor_id"),
        @Index(name = "idx_audit_action", columnList = "action"),
        @Index(name = "idx_audit_created", columnList = "created_at")
})
@Getter
@Setter
public class AuditLog extends BaseEntity {
    @Column(length = 80)
    private String actor;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(nullable = false, length = 100)
    private String action;

    @Column(length = 80)
    private String entityType;

    @Column(name = "entity_id")
    private Long entityId;

    @Column(length = 1000)
    private String description;

    @Column(length = 80)
    private String ipAddress;

    @Column(length = 300)
    private String userAgent;

    @Transient
    private transient UserAccount actorRef;

    public AuditLog() {
    }

    public AuditLog(UserAccount actor, String action, String entityType, Long entityId, String description) {
        this.actor = actor != null ? actor.getUsername() : "system";
        this.actorId = actor != null ? actor.getId() : null;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.description = description;
    }
}
