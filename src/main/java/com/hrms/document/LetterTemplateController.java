package com.hrms.document;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/documents/templates")
public class LetterTemplateController extends CrudController<LetterTemplate> {

    public LetterTemplateController(LetterTemplateService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission("DOCUMENT.TEMPLATE.MANAGE")
    public ApiResponse<PageResponse<LetterTemplate>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission("DOCUMENT.TEMPLATE.MANAGE")
    public ApiResponse<LetterTemplate> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("DOCUMENT.TEMPLATE.MANAGE")
    public ApiResponse<LetterTemplate> create(@Valid @RequestBody LetterTemplate entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("DOCUMENT.TEMPLATE.MANAGE")
    public ApiResponse<LetterTemplate> update(@PathVariable Long id, @RequestBody LetterTemplate entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("DOCUMENT.TEMPLATE.MANAGE")
    public ApiResponse<LetterTemplate> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }
}
