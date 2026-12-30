package com.hrms.notification;

import com.hrms.common.ApiResponse;
import com.hrms.security.UserDetailsServiceImpl;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<java.util.List<Notification>> inbox() {
        Long userId = UserDetailsServiceImpl.current().getId();
        return ApiResponse.ok(notificationService.inbox(userId));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unreadCount() {
        Long userId = UserDetailsServiceImpl.current().getId();
        return ApiResponse.ok(Map.of("count", notificationService.unreadCount(userId)));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<Notification> markRead(@PathVariable Long id) {
        Long userId = UserDetailsServiceImpl.current().getId();
        return ApiResponse.ok(notificationService.markRead(id, userId));
    }

    @PostMapping("/read-all")
    public ApiResponse<Void> markAllRead() {
        notificationService.markAllRead(UserDetailsServiceImpl.current().getId());
        return ApiResponse.ok("All notifications marked as read", null);
    }
}
