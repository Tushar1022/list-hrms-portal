package com.grampanchayat.erp.service;

import com.grampanchayat.erp.entity.Notice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface NoticeService {
    Notice createNotice(Notice notice, Long createdBy);
    Notice updateNotice(Long noticeId, Notice notice);
    void deleteNotice(Long noticeId);
    Notice getNoticeById(Long noticeId);
    List<Notice> getAllActiveNotices();
    List<Notice> getNoticesByVillage(Long villageId);
    Page<Notice> getNotices(Pageable pageable);
    Long getActiveNoticesCount();}