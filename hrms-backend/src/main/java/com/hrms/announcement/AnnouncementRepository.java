package com.hrms.announcement;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface AnnouncementRepository extends BaseRepository<Announcement> {
    List<Announcement> findByActiveTrueAndPublishedTrueOrderByPinnedDescPublishAtDesc();
}
