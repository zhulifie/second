package com.enterprise.scaffold.user.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("sys_permission")
public class SysPermissionDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String permCode;
    private String permName;
    private String remark;
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public String getPermCode() { return permCode; } public void setPermCode(String permCode) { this.permCode = permCode; }
    public String getPermName() { return permName; } public void setPermName(String permName) { this.permName = permName; }
    public String getRemark() { return remark; } public void setRemark(String remark) { this.remark = remark; }
}
