package com.enterprise.scaffold.user.domain.role;

public class SysRole {
    private Long id;
    private String roleCode;
    private String roleName;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRoleCode() { return roleCode; }
    public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
