package com.hrms.settings;

import com.hrms.common.ApiResponse;
import com.hrms.common.BusinessException;
import com.hrms.security.RequirePermission;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/settings")
public class SystemSettingsController {

    private final SystemSettingService service;

    public SystemSettingsController(SystemSettingService service) {
        this.service = service;
    }

    @GetMapping
    @RequirePermission("SYSTEM.SETTINGS.VIEW")
    public ApiResponse<List<SystemSetting>> list(@RequestParam(required = false) String category,
                                                 @RequestParam(required = false) String search) {
        return ApiResponse.ok(service.list(category, search));
    }

    @GetMapping("/public")
    @RequirePermission("SYSTEM.SETTINGS.VIEW")
    public ApiResponse<List<SystemSetting>> publicSettings() {
        return ApiResponse.ok(service.listPublic());
    }

    @GetMapping("/{key}")
    @RequirePermission("SYSTEM.SETTINGS.VIEW")
    public ApiResponse<SystemSetting> get(@PathVariable String key) {
        return ApiResponse.ok(service.getByKey(key));
    }

    @PutMapping("/{key}")
    @RequirePermission("SYSTEM.SETTINGS.MANAGE")
    public ApiResponse<SystemSetting> update(@PathVariable String key, @RequestBody Map<String, Object> body) {
        return ApiResponse.ok("Setting updated", service.upsert(key, body));
    }

    @PutMapping("/bulk")
    @RequirePermission("SYSTEM.SETTINGS.MANAGE")
    public ApiResponse<List<SystemSetting>> bulkUpdate(@RequestBody Object payload) {
        return ApiResponse.ok("Settings updated", service.bulkUpsert(parseBulkItems(payload)));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseBulkItems(Object payload) {
        List<Map<String, Object>> items = new ArrayList<>();
        if (payload == null) throw new BusinessException("Request body is required");
        if (payload instanceof List<?> list) {
            for (Object item : list) {
                if (!(item instanceof Map<?, ?> map)) throw new BusinessException("Bulk items must be objects");
                items.add(toStringKeyMap(map));
            }
            return items;
        }
        if (payload instanceof Map<?, ?> map) {
            if (map.get("settings") instanceof List<?> list) {
                for (Object item : list) {
                    if (!(item instanceof Map<?, ?> entry)) throw new BusinessException("Bulk settings items must be objects");
                    items.add(toStringKeyMap(entry));
                }
                return items;
            }
            if (map.get("settings") instanceof Map<?, ?> settingsMap) {
                for (Map.Entry<?, ?> entry : settingsMap.entrySet()) {
                    items.add(wrapEntry(entry.getKey(), entry.getValue()));
                }
                return items;
            }
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                items.add(wrapEntry(entry.getKey(), entry.getValue()));
            }
            return items;
        }
        throw new BusinessException("Unsupported bulk payload format");
    }

    private Map<String, Object> wrapEntry(Object key, Object value) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("settingKey", key == null ? null : String.valueOf(key));
        m.put("settingValue", value);
        return m;
    }

    private Map<String, Object> toStringKeyMap(Map<?, ?> map) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : map.entrySet()) {
            if (e.getKey() != null) out.put(String.valueOf(e.getKey()), e.getValue());
        }
        return out;
    }
}
