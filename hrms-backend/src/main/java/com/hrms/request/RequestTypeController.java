package com.hrms.request;

import com.hrms.common.ApiResponse;
import com.hrms.common.CrudController;
import com.hrms.common.PageResponse;
import com.hrms.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/requests/types")
public class RequestTypeController extends CrudController<RequestType> {

    public RequestTypeController(RequestTypeService service) {
        super(service);
    }

    @Override
    @GetMapping
    @RequirePermission("REQUEST.TYPE.VIEW")
    public ApiResponse<PageResponse<RequestType>> list(@RequestParam MultiValueMap<String, String> params) {
        return super.list(params);
    }

    @Override
    @GetMapping("/{id}")
    @RequirePermission("REQUEST.TYPE.VIEW")
    public ApiResponse<RequestType> get(@PathVariable Long id) {
        return super.get(id);
    }

    @Override
    @PostMapping
    @RequirePermission("REQUEST.TYPE.MANAGE")
    public ApiResponse<RequestType> create(@Valid @RequestBody RequestType entity) {
        return super.create(entity);
    }

    @Override
    @PutMapping("/{id}")
    @RequirePermission("REQUEST.TYPE.MANAGE")
    public ApiResponse<RequestType> update(@PathVariable Long id, @RequestBody RequestType entity) {
        return super.update(id, entity);
    }

    @Override
    @DeleteMapping("/{id}")
    @RequirePermission("REQUEST.TYPE.MANAGE")
    public ApiResponse<RequestType> deactivate(@PathVariable Long id) {
        return super.deactivate(id);
    }
}
