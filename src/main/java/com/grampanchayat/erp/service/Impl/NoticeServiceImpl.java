package com.grampanchayat.erp.service.Impl;

import com.grampanchayat.erp.entity.Notice;
import com.grampanchayat.erp.entity.User;
import com.grampanchayat.erp.repository.NoticeRepository;
import com.grampanchayat.erp.repository.UserRepository;
import com.grampanchayat.erp.service.NoticeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NoticeServiceImpl implements NoticeService {

    @Autowired
    private NoticeRepository noticeRepository;

    @Autowired
    private UserRepository userRepository;

    @Override
    public Notice createNotice(Notice notice, Long createdBy) {
        User user = userRepository.findById(createdBy)
                .orElseThrow(() -> new RuntimeException("User not found"));

        notice.setCreatedBy(user);
        notice.setCreatedAt(LocalDateTime.now());
        notice.setIsActive(true);

        return noticeRepository.save(notice);
    }

    @Override
    public Notice updateNotice(Long noticeId, Notice noticeDetails) {
        Notice notice = noticeRepository.findById(noticeId)
                .orElseThrow(() -> new RuntimeException("Notice not found"));

        if (noticeDetails.getTitle() != null) {
            notice.setTitle(noticeDetails.getTitle());
        }
        if (noticeDetails.getContent() != null) {
            notice.setContent(noticeDetails.getContent());
        }
//        if (noticeDetails.getNoticeType() != null) {
//            notice.setNoticeType(noticeDetails.getNoticeType());
//        }
        if (noticeDetails.getTargetAudience() != null) {
            notice.setTargetAudience(noticeDetails.getTargetAudience());
        }
        if (noticeDetails.getStartDate() != null) {
            notice.setStartDate(noticeDetails.getStartDate());
        }
        if (noticeDetails.getEndDate() != null) {
            notice.setEndDate(noticeDetails.getEndDate());
        }
        if (noticeDetails.getIsActive() != null) {
            notice.setIsActive(noticeDetails.getIsActive());
        }

        notice.setUpdatedAt(LocalDateTime.now());

        return noticeRepository.save(notice);
    }

    @Override
    public void deleteNotice(Long noticeId) {
        Notice notice = noticeRepository.findById(noticeId)
                .orElseThrow(() -> new RuntimeException("Notice not found"));
        notice.setIsActive(false);
        noticeRepository.save(notice);
    }

    @Override
    public Notice getNoticeById(Long noticeId) {
        return noticeRepository.findById(noticeId)
                .orElseThrow(() -> new RuntimeException("Notice not found"));
    }

    @Override
    public List<Notice> getAllActiveNotices() {
        return noticeRepository.findActiveNotices(LocalDateTime.now());
    }

    @Override
    public List<Notice> getNoticesByVillage(Long villageId) {
        return noticeRepository.findByVillageIdAndActive(villageId);
    }

    @Override
    public Page<Notice> getNotices(Pageable pageable) {
        return noticeRepository.findAll(pageable);
    }

    @Override
    public Long getActiveNoticesCount() {
        return noticeRepository.countByIsActiveTrue();
    }
}