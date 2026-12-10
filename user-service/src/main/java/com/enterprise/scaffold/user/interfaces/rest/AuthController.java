package com.enterprise.scaffold.user.interfaces.rest;

import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.user.application.AuthApplicationService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthApplicationService authApplicationService;

    public AuthController(AuthApplicationService authApplicationService) {
        this.authApplicationService = authApplicationService;
    }

    @PostMapping("/login")
    public ApiResponse<Map<String, Object>> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        AuthApplicationService.LoginResult result = authApplicationService.login(
                request.getUsername(), request.getPassword(), httpRequest.getRemoteAddr());
        Map<String, Object> data = new HashMap<String, Object>();
        data.put("token", result.getToken());
        data.put("userId", result.getUser().getUserId());
        data.put("username", result.getUser().getUsername());
        data.put("superAdmin", result.getUser().isSuperAdmin());
        data.put("roles", result.getUser().getRoles());
        data.put("permissions", result.getUser().getPermissions());
        return ApiResponse.ok(data);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestHeader(value = "Authorization", required = false) String token,
                                    HttpServletRequest request) {
        authApplicationService.logout(token, request.getRemoteAddr());
        return ApiResponse.ok();
    }

    public static class LoginRequest {
        @NotBlank(message = "用户名不能为空")
        private String username;
        @NotBlank(message = "密码不能为空")
        private String password;
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }
}
