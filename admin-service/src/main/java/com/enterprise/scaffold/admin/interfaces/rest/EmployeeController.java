package com.enterprise.scaffold.admin.interfaces.rest;

import com.enterprise.scaffold.admin.application.EmployeeApplicationService;
import com.enterprise.scaffold.admin.domain.employee.EmployeeExportQuery;
import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.api.PageRequest;
import com.enterprise.scaffold.common.api.PageResponse;
import com.enterprise.scaffold.common.security.RequirePermission;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;

@RestController
@RequestMapping("/api/employees")
@Validated
public class EmployeeController {
    private final EmployeeApplicationService employeeApplicationService;

    public EmployeeController(EmployeeApplicationService employeeApplicationService) {
        this.employeeApplicationService = employeeApplicationService;
    }

    @GetMapping
    @RequirePermission("employee:list")
    public ApiResponse<PageResponse<EmployeeApplicationService.EmployeeView>> page(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String department,
            @Valid PageRequest pageRequest) {
        EmployeeExportQuery query = new EmployeeExportQuery(name, department, null, null, null);
        return ApiResponse.ok(employeeApplicationService.page(query, pageRequest.getPageNo(), pageRequest.getPageSize()));
    }

    @GetMapping("/{id}")
    @RequirePermission("employee:list")
    public ApiResponse<EmployeeApplicationService.EmployeeView> detail(@PathVariable Long id) {
        return ApiResponse.ok(employeeApplicationService.detail(id));
    }

    @PutMapping("/{id}/remark")
    @RequirePermission("employee:list")
    public ApiResponse<Void> saveRemark(@PathVariable Long id, @Valid @RequestBody RemarkRequest request) {
        employeeApplicationService.saveRemark(id, request.getRemark());
        return ApiResponse.ok();
    }

    public static class RemarkRequest {
        @NotBlank
        private String remark;
        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }
    }
}
