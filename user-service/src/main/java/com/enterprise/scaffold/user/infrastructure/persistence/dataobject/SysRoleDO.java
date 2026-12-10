package com.enterprise.scaffold.user.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("sys_role")
public class SysRoleDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String roleCode;
    private String roleName;
    private String remark;
    private java.time.LocalDateTime createdTime;
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public String getRoleCode() { return roleCode; } public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
    public String getRoleName() { return roleName; } public void setRoleName(String roleName) { this.roleName = roleName; }
    public String getRemark() { return remark; } public void setRemark(String remark) { this.remark = remark; }
    public java.time.LocalDateTime getCreatedTime() { return createdTime; } public void setCreatedTime(java.time.LocalDateTime createdTime) { this.createdTime = createdTime; }
}
