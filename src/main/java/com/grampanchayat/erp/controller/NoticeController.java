package com.grampanchayat.erp.controller;

import com.grampanchayat.erp.dto.response.ApiResponse;
import com.grampanchayat.erp.entity.Notice;
import com.grampanchayat.erp.service.NoticeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notices")
@CrossOrigin(origins = "*", maxAge = 3600)
public class NoticeController {

    @Autowired
    private NoticeService noticeService;

    @GetMapping("/active")
    public ResponseEntity<List<Notice>> getActiveNotices() {
        List<Notice> notices = noticeService.getAllActiveNotices();
        return ResponseEntity.ok(notices);
    }

    @GetMapping
    public ResponseEntity<Page<Notice>> getAllNotices(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Notice> notices = noticeService.getNotices(pageable);
        return ResponseEntity.ok(notices);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Notice> getNoticeById(@PathVariable Long id) {
        Notice notice = noticeService.getNoticeById(id);
        return ResponseEntity.ok(notice);
    }

    @PostMapping
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<Notice> createNotice(@RequestBody Notice notice,
                                               @RequestParam Long createdBy) {
        Notice createdNotice = noticeService.createNotice(notice, createdBy);
        return ResponseEntity.ok(createdNotice);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<Notice> updateNotice(@PathVariable Long id,
                                               @RequestBody Notice noticeDetails) {
        Notice updatedNotice = noticeService.updateNotice(id, noticeDetails);
        return ResponseEntity.ok(updatedNotice);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<ApiResponse> deleteNotice(@PathVariable Long id) {
        noticeService.deleteNotice(id);
        return ResponseEntity.ok(ApiResponse.success("Notice deleted successfully"));
    }

    @GetMapping("/village/{villageId}")
    public ResponseEntity<List<Notice>> getNoticesByVillage(@PathVariable Long villageId) {
        List<Notice> notices = noticeService.getNoticesByVillage(villageId);
        return ResponseEntity.ok(notices);
    }

    @GetMapping("/stats/count")
    public ResponseEntity<ApiResponse> getNoticeStats() {
        Long activeNotices = noticeService.getActiveNoticesCount();
        return ResponseEntity.ok(ApiResponse.success("Notice statistics", activeNotices));
    }
}