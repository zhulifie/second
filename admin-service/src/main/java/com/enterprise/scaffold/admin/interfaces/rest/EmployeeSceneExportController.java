package com.enterprise.scaffold.admin.interfaces.rest;

import com.enterprise.scaffold.admin.application.export.DepartmentStatisticsReportHandler;
import com.enterprise.scaffold.admin.application.export.EmployeeStatusMultiSheetExportDefinition;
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

/**
 * 另外两种导出场景的提交入口。编码和单 sheet 的 {@code company-employee} 分开：
 * <ul>
 *   <li>{@code POST /api/employees/exports/status-sheets}：多 sheet，「在职员工」「离职员工」</li>
 *   <li>{@code POST /api/employees/exports/department-report}：统计报表，按部门分组</li>
 * </ul>
 * 进度和下载沿用 {@code GET /api/exports/{taskId}} 和 {@code GET /api/exports/{taskId}/download}。
 * 权限沿用 {@code export:employee}，不新增权限码。
 */
@RestController
@RequestMapping("/api/employees/exports")
public class EmployeeSceneExportController {

    private final ExportApplicationService exportApplicationService;

    public EmployeeSceneExportController(ExportApplicationService exportApplicationService) {
        this.exportApplicationService = exportApplicationService;
    }

    @PostMapping("/status-sheets")
    @RequirePermission("export:employee")
    public ApiResponse<ExportTaskResponse> submitStatusSheets(
            @RequestBody(required = false) EmployeeExportRequest request) {
        return ApiResponse.ok(ExportTaskAssembler.toResponse(exportApplicationService.submit(
                EmployeeStatusMultiSheetExportDefinition.CODE, toQuery(request))));
    }

    @PostMapping("/department-report")
    @RequirePermission("export:employee")
    public ApiResponse<ExportTaskResponse> submitDepartmentReport(
            @RequestBody(required = false) EmployeeExportRequest request) {
        return ApiResponse.ok(ExportTaskAssembler.toResponse(exportApplicationService.submit(
                DepartmentStatisticsReportHandler.CODE, toQuery(request))));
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
