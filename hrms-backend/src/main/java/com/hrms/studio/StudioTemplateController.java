package com.hrms.studio;

import com.hrms.common.ApiResponse;
import com.hrms.security.RequirePermission;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/studio/templates")
public class StudioTemplateController {

    private final StudioDocumentTemplateService templateService;

    public StudioTemplateController(StudioDocumentTemplateService templateService) {
        this.templateService = templateService;
    }

    @GetMapping
    @RequirePermission("DOCUMENT.STUDIO.VIEW")
    public ApiResponse<List<StudioDocumentTemplate>> list() {
        return ApiResponse.ok(templateService.list());
    }

    @GetMapping("/{id}")
    @RequirePermission("DOCUMENT.STUDIO.VIEW")
    public ApiResponse<StudioDocumentTemplate> get(@PathVariable Long id) {
        return ApiResponse.ok(templateService.get(id));
    }

    @PostMapping
    @RequirePermission("DOCUMENT.STUDIO.TEMPLATE.MANAGE")
    public ApiResponse<StudioDocumentTemplate> create(@RequestBody StudioDocumentTemplate template) {
        return ApiResponse.ok("Template created", templateService.create(template));
    }

    @PutMapping("/{id}")
    @RequirePermission("DOCUMENT.STUDIO.TEMPLATE.MANAGE")
    public ApiResponse<StudioDocumentTemplate> update(@PathVariable Long id,
                                                      @RequestBody StudioDocumentTemplate template) {
        return ApiResponse.ok("Template updated", templateService.update(id, template));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("DOCUMENT.STUDIO.TEMPLATE.MANAGE")
    public ApiResponse<StudioDocumentTemplate> deactivate(@PathVariable Long id) {
        return ApiResponse.ok("Template deactivated", templateService.deactivate(id));
    }
}
