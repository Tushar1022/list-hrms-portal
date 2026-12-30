package com.hrms.settings;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface SystemSettingRepository extends BaseRepository<SystemSetting> {
    Optional<SystemSetting> findBySettingKey(String settingKey);
    Optional<SystemSetting> findBySettingKeyIgnoreCase(String settingKey);
    boolean existsBySettingKey(String settingKey);
}
