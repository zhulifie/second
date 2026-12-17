package com.enterprise.scaffold.user.interfaces.rest;

import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.UserContext;
import com.enterprise.scaffold.user.application.AuthApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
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
        data.put("mustChangePassword", result.getUser().isMustChangePassword());
        data.put("roles", result.getUser().getRoles());
        data.put("permissions", result.getUser().getPermissions());
        return ApiResponse.ok(data);
    }

    /** 当前登录用户（mustChangePassword 用户也可访问，用于前端判断是否强制改密）。 */
    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> me() {
        LoginUser user = UserContext.require();
        Map<String, Object> data = new HashMap<String, Object>();
        data.put("userId", user.getUserId());
        data.put("username", user.getUsername());
        data.put("superAdmin", user.isSuperAdmin());
        data.put("mustChangePassword", user.isMustChangePassword());
        data.put("roles", user.getRoles());
        data.put("permissions", user.getPermissions());
        return ApiResponse.ok(data);
    }

    /** 修改本人密码：校验旧口令与新口令强度，成功后清除 mustChangePassword 并吊销其他会话。 */
    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                            @RequestHeader(value = "Authorization", required = false) String token,
                                            HttpServletRequest httpRequest) {
        authApplicationService.changePassword(UserContext.require(), request.getOldPassword(),
                request.getNewPassword(), token, httpRequest.getRemoteAddr());
        return ApiResponse.ok();
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestHeader(value = "Authorization", required = false) String token,
                                    HttpServletRequest request) {
        authApplicationService.logout(token, request.getRemoteAddr());
        return ApiResponse.ok();
    }

    public static class ChangePasswordRequest {
        @NotBlank(message = "旧密码不能为空")
        private String oldPassword;
        @NotBlank(message = "新密码不能为空")
        private String newPassword;
        public String getOldPassword() { return oldPassword; }
        public void setOldPassword(String oldPassword) { this.oldPassword = oldPassword; }
        public String getNewPassword() { return newPassword; }
        public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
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
