package com.hrms.announcement;

import com.hrms.common.ApiResponse;
import com.hrms.security.RequirePermission;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/announcements")
public class AnnouncementController {

    private final AnnouncementService service;

    public AnnouncementController(AnnouncementService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<Announcement>> visible() {
        return ApiResponse.ok(service.visible());
    }

    @GetMapping("/all")
    @RequirePermission("ANNOUNCEMENT.MANAGE")
    public ApiResponse<List<Announcement>> all() {
        return ApiResponse.ok(service.all());
    }

    @GetMapping("/{id}")
    public ApiResponse<Announcement> get(@PathVariable Long id) {
        return service.visible().stream().filter(a -> a.getId().equals(id)).findFirst()
                .map(ApiResponse::ok)
                .orElseThrow(() -> new com.hrms.common.ResourceNotFoundException("Announcement", id));
    }

    @PostMapping
    @RequirePermission("ANNOUNCEMENT.MANAGE")
    public ApiResponse<Announcement> create(@RequestBody Announcement request) {
        return ApiResponse.ok("Announcement created", service.save(request, null));
    }

    @PutMapping("/{id}")
    @RequirePermission("ANNOUNCEMENT.MANAGE")
    public ApiResponse<Announcement> update(@PathVariable Long id, @RequestBody Announcement request) {
        return ApiResponse.ok("Announcement updated", service.save(request, id));
    }

    @PostMapping("/{id}/publish")
    @RequirePermission("ANNOUNCEMENT.MANAGE")
    public ApiResponse<Announcement> publish(@PathVariable Long id) {
        return ApiResponse.ok("Announcement published", service.publish(id));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("ANNOUNCEMENT.MANAGE")
    public ApiResponse<Announcement> deactivate(@PathVariable Long id) {
        return ApiResponse.ok("Announcement deactivated", service.deactivate(id));
    }
}
