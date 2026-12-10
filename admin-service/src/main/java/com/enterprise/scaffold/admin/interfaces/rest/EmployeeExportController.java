package com.enterprise.scaffold.admin.interfaces.rest;

import com.enterprise.scaffold.admin.application.export.EmployeePagedExportHandler;
import com.enterprise.scaffold.admin.application.service.ExportApplicationService;
import com.enterprise.scaffold.admin.domain.employee.EmployeeExportQuery;
import com.enterprise.scaffold.admin.interfaces.assembler.ExportTaskAssembler;
import com.enterprise.scaffold.admin.interfaces.dto.EmployeeExportRequest;
import com.enterprise.scaffold.admin.interfaces.dto.ExportTaskResponse;
import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.security.RequirePermission;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/employees/exports")
public class EmployeeExportController {
    private final ExportApplicationService exportApplicationService;

    public EmployeeExportController(ExportApplicationService exportApplicationService) {
        this.exportApplicationService = exportApplicationService;
    }

    @PostMapping
    @RequirePermission("export:employee")
    public ApiResponse<ExportTaskResponse> submit(@RequestBody(required = false) EmployeeExportRequest request) {
        return ApiResponse.ok(ExportTaskAssembler.toResponse(
                exportApplicationService.submit(EmployeePagedExportHandler.CODE, toQuery(request))));
    }

    private static EmployeeExportQuery toQuery(EmployeeExportRequest request) {
        if (request == null) {
            return EmployeeExportQuery.empty();
        }
        return new EmployeeExportQuery(
                request.getName(),
                request.getDepartment(),
                request.getPosition(),
                request.getGender(),
                request.getStatus());
    }
}
