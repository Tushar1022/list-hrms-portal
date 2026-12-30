package com.hrms.schedule;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/schedule/shifts")
public class ShiftController extends CrudController<Shift> {

    public ShiftController(ShiftService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission("SCHEDULE.VIEW")
    public ApiResponse<PageResponse<Shift>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission("SCHEDULE.VIEW")
    public ApiResponse<Shift> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("SCHEDULE.MANAGE")
    public ApiResponse<Shift> create(@Valid @RequestBody Shift entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("SCHEDULE.MANAGE")
    public ApiResponse<Shift> update(@PathVariable Long id, @RequestBody Shift entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("SCHEDULE.MANAGE")
    public ApiResponse<Shift> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }
}
