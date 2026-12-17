package com.enterprise.scaffold.common.security;

import java.io.Serializable;
import java.util.Collections;
import java.util.Set;

public class LoginUser implements Serializable {
    private Long userId;
    private String username;
    private boolean superAdmin;
    /** 是否必须先修改初始/引导密码；为 true 时只能访问改密/登出/当前用户接口。 */
    private boolean mustChangePassword;
    private Set<String> roles = Collections.emptySet();
    private Set<String> permissions = Collections.emptySet();

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public boolean isSuperAdmin() { return superAdmin; }
    public void setSuperAdmin(boolean superAdmin) { this.superAdmin = superAdmin; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }
    public Set<String> getRoles() { return roles; }
    public void setRoles(Set<String> roles) { this.roles = roles; }
    public Set<String> getPermissions() { return permissions; }
    public void setPermissions(Set<String> permissions) { this.permissions = permissions; }

    public boolean hasPermission(String code) {
        if (superAdmin) {
            return true;
        }
        return permissions != null && permissions.contains(code);
    }
}
