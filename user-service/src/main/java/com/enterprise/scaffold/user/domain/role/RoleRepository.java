package com.enterprise.scaffold.user.domain.role;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface RoleRepository {
    List<SysRole> findAll();
    Optional<SysRole> findById(Long id);
    Set<String> findRoleCodesByUserId(Long userId);
    Set<String> findPermissionCodesByUserId(Long userId);
    Set<String> findPermissionCodesByRoleId(Long roleId);
    void replaceUserRoles(Long userId, List<Long> roleIds);
    void replaceRolePermissions(Long roleId, List<Long> permissionIds);
    List<PermissionItem> findAllPermissions();

    class PermissionItem {
        private Long id;
        private String permCode;
        private String permName;
        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getPermCode() { return permCode; }
        public void setPermCode(String permCode) { this.permCode = permCode; }
        public String getPermName() { return permName; }
        public void setPermName(String permName) { this.permName = permName; }
    }
}
