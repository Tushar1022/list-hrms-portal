package com.hrms.payroll;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payroll/structures")
public class SalaryStructureController extends CrudController<SalaryStructure> {

    private final SalaryStructureService structureService;

    public SalaryStructureController(SalaryStructureService structureService) {
        super(structureService);
        this.structureService = structureService;
    }

    @Override
    @GetMapping
    @RequirePermission("PAYROLL.VIEW.ALL")
    public ApiResponse<PageResponse<SalaryStructure>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission("PAYROLL.VIEW.ALL")
    public ApiResponse<SalaryStructure> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<SalaryStructure> create(@Valid @RequestBody SalaryStructure entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<SalaryStructure> update(@PathVariable Long id, @RequestBody SalaryStructure entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<SalaryStructure> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }

    @GetMapping("/{id}/components")
    @RequirePermission("PAYROLL.VIEW.ALL")
    public ApiResponse<List<SalaryStructureComponent>> components(@PathVariable Long id) {
        return ApiResponse.ok(structureService.components(id));
    }

    @PostMapping("/{id}/components")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<SalaryStructureComponent> addComponent(@PathVariable Long id,
                                                              @Valid @RequestBody SalaryStructureService.ComponentRequest request) {
        return ApiResponse.ok("Component added", structureService.addComponent(id, request));
    }

    @DeleteMapping("/{id}/components/{componentId}")
    @RequirePermission("PAYROLL.CONFIGURE")
    public ApiResponse<SalaryStructureComponent> removeComponent(@PathVariable Long id, @PathVariable Long componentId) {
        return ApiResponse.ok("Component removed", structureService.removeComponent(id, componentId));
    }
}
