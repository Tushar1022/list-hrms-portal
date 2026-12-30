package com.hrms.reward;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rewards/categories")
public class RecognitionCategoryController extends CrudController<RecognitionCategory> {

    public RecognitionCategoryController(RecognitionCategoryService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission("REWARD.VIEW")
    public ApiResponse<PageResponse<RecognitionCategory>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission("REWARD.VIEW")
    public ApiResponse<RecognitionCategory> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("REWARD.CATEGORY.MANAGE")
    public ApiResponse<RecognitionCategory> create(@Valid @RequestBody RecognitionCategory entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("REWARD.CATEGORY.MANAGE")
    public ApiResponse<RecognitionCategory> update(@PathVariable Long id, @RequestBody RecognitionCategory entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("REWARD.CATEGORY.MANAGE")
    public ApiResponse<RecognitionCategory> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }
}
