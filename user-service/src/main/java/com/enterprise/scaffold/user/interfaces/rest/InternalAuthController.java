package com.enterprise.scaffold.user.interfaces.rest;

import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.ServiceAuthConstants;
import com.enterprise.scaffold.user.application.AuthApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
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
}
