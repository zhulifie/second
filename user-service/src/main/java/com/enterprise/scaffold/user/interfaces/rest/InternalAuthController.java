package com.enterprise.scaffold.user.interfaces.rest;

import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.ServiceAuthConstants;
import com.enterprise.scaffold.user.application.AuthApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/auth")
public class InternalAuthController {
    private final AuthApplicationService authApplicationService;

    public InternalAuthController(AuthApplicationService authApplicationService) {
        this.authApplicationService = authApplicationService;
    }

    @GetMapping("/current")
    public ApiResponse<LoginUser> current(@RequestHeader(ServiceAuthConstants.USER_TOKEN_HEADER) String authorization) {
        return ApiResponse.ok(authApplicationService.requireByToken(authorization));
    }

    /**
     * 审批处理人资格校验（仅服务间调用）：用户存在、启用且拥有 approval:operate
     * 权限（或 superAdmin）时返回 true。service-token 由 AuthFilter 对 /internal/** 统一校验，
     * 本接口不要求用户 token。
     */
    @GetMapping("/approval-handler/{userId}")
    public ApiResponse<Boolean> approvalHandler(@PathVariable Long userId) {
        return ApiResponse.ok(authApplicationService.isEligibleApprovalHandler(userId));
    }
}
