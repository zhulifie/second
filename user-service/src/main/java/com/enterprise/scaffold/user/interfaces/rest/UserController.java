package com.enterprise.scaffold.user.interfaces.rest;

import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.api.PageRequest;
import com.enterprise.scaffold.common.api.PageResponse;
import com.enterprise.scaffold.common.security.RequirePermission;
import com.enterprise.scaffold.user.application.UserApplicationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import java.util.List;

@RestController
@RequestMapping("/api/users")
@Validated
public class UserController {
    private final UserApplicationService userApplicationService;

    public UserController(UserApplicationService userApplicationService) {
        this.userApplicationService = userApplicationService;
    }

    @GetMapping
    @RequirePermission("user:list")
    public ApiResponse<PageResponse<UserApplicationService.UserView>> page(
            @RequestParam(required = false) String username,
            @Valid PageRequest pageRequest) {
        return ApiResponse.ok(userApplicationService.page(username, pageRequest.getPageNo(), pageRequest.getPageSize()));
    }

    @GetMapping("/{id}")
    @RequirePermission("user:view")
    public ApiResponse<UserApplicationService.UserView> detail(@PathVariable Long id) {
        return ApiResponse.ok(userApplicationService.getById(id));
    }

    @PostMapping
    @RequirePermission("user:create")
    public ApiResponse<UserApplicationService.UserView> create(@Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.ok(userApplicationService.create(
                request.getUsername(), request.getPassword(), request.getNickname(),
                request.getMobile(), request.getEmail(), request.getRoleIds()));
    }

    @PutMapping("/{id}")
    @RequirePermission("user:update")
    public ApiResponse<UserApplicationService.UserView> update(@PathVariable Long id,
                                                               @Valid @RequestBody UpdateUserRequest request) {
        return ApiResponse.ok(userApplicationService.updateProfile(id, request.getNickname(), request.getMobile(), request.getEmail()));
    }

    @PutMapping("/{id}/roles")
    @RequirePermission("role:assign")
    public ApiResponse<Void> assignRoles(@PathVariable Long id, @RequestBody(required = false) AssignRolesRequest request) {
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空；如需清空角色请传 {\"roleIds\":[]}");
        }
        userApplicationService.assignRoles(id, request.getRoleIds());
        return ApiResponse.ok();
    }

    public static class CreateUserRequest {
        @NotBlank private String username;
        @NotBlank private String password;
        @NotBlank private String nickname;
        private String mobile;
        private String email;
        private List<Long> roleIds;
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getNickname() { return nickname; }
        public void setNickname(String nickname) { this.nickname = nickname; }
        public String getMobile() { return mobile; }
        public void setMobile(String mobile) { this.mobile = mobile; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public List<Long> getRoleIds() { return roleIds; }
        public void setRoleIds(List<Long> roleIds) { this.roleIds = roleIds; }
    }

    public static class UpdateUserRequest {
        @NotBlank private String nickname;
        private String mobile;
        private String email;
        public String getNickname() { return nickname; }
        public void setNickname(String nickname) { this.nickname = nickname; }
        public String getMobile() { return mobile; }
        public void setMobile(String mobile) { this.mobile = mobile; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
    }

    public static class AssignRolesRequest {
        private List<Long> roleIds;
        public List<Long> getRoleIds() { return roleIds; }
        public void setRoleIds(List<Long> roleIds) { this.roleIds = roleIds; }
    }
}
