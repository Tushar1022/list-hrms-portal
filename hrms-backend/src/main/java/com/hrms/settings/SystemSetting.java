package com.hrms.settings;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "system_settings", uniqueConstraints = {
        @UniqueConstraint(name = "uk_system_setting_key", columnNames = "setting_key")
}, indexes = {
        @Index(name = "idx_system_setting_category", columnList = "category")
})
@Getter
@Setter
public class SystemSetting extends BaseEntity {

    @Column(name = "setting_key", nullable = false, length = 120)
    private String settingKey;

    @Column(name = "setting_value", columnDefinition = "TEXT")
    private String settingValue = "";

    @Column(nullable = false, length = 60)
    private String category = "GENERAL";

    @Column(name = "data_type", nullable = false, length = 20)
    private String dataType = "STRING";

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private boolean editable = true;

    @Column(name = "is_sensitive", nullable = false)
    private boolean sensitive;
}
