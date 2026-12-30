package com.hrms.notification;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface NotificationRepository extends BaseRepository<Notification> {
    List<Notification> findByUserIdAndActiveTrueOrderByCreatedAtDesc(Long userId);
    long countByUserIdAndReadFalseAndActiveTrue(Long userId);
}
