package com.enterprise.scaffold.user.interfaces.rest;

import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.api.PageRequest;
import com.enterprise.scaffold.common.api.PageResponse;
import com.enterprise.scaffold.common.security.RequirePermission;
import com.enterprise.scaffold.user.application.RoleApplicationService;
import com.enterprise.scaffold.user.domain.role.RoleRepository;
import com.enterprise.scaffold.user.domain.role.SysRole;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/roles")
@Validated
public class RoleController {
    private final RoleApplicationService roleApplicationService;

    public RoleController(RoleApplicationService roleApplicationService) {
        this.roleApplicationService = roleApplicationService;
    }

    @GetMapping
    @RequirePermission("role:list")
    public ApiResponse<PageResponse<SysRole>> page(@Valid PageRequest pageRequest) {
        return ApiResponse.ok(roleApplicationService.page(pageRequest.getPageNo(), pageRequest.getPageSize()));
    }

    @GetMapping("/permissions")
    @RequirePermission("role:list")
    public ApiResponse<List<RoleRepository.PermissionItem>> permissions() {
        return ApiResponse.ok(roleApplicationService.permissions());
    }

    @PutMapping("/{id}/permissions")
    @RequirePermission("role:assign")
    public ApiResponse<Void> assign(@PathVariable Long id, @RequestBody(required = false) AssignPermRequest request) {
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空；如需清空权限请传 {\"permissionIds\":[]}");
        }
        roleApplicationService.assignPermissions(id, request.getPermissionIds());
        return ApiResponse.ok();
    }

    public static class AssignPermRequest {
        private List<Long> permissionIds;
        public List<Long> getPermissionIds() { return permissionIds; }
        public void setPermissionIds(List<Long> permissionIds) { this.permissionIds = permissionIds; }
    }
}
