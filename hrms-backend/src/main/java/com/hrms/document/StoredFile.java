package com.hrms.document;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "stored_files", indexes = {
        @Index(name = "idx_stored_file_owner", columnList = "owner_employee_id"),
        @Index(name = "idx_stored_file_category", columnList = "category")
})
@Getter
@Setter
public class StoredFile extends BaseEntity {
    @Column(nullable = false, length = 255)
    private String originalName;

    @Column(nullable = false, length = 255)
    private String storedName;

    @Column(nullable = false, length = 120)
    private String contentType;

    @Column(nullable = false)
    private long size;

    @Column(nullable = false, length = 60)
    private String category;

    @Column(name = "owner_employee_id")
    private Long ownerEmployeeId;

    @Column(length = 40)
    private String visibility = "PRIVATE";
}
