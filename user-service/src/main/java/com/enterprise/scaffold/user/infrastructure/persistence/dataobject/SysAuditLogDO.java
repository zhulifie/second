package com.enterprise.scaffold.user.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("sys_audit_log")
public class SysAuditLogDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String username;
    private String action;
    private String detail;
    private String ip;
    private String traceId;
    private java.time.LocalDateTime createdTime;
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; } public void setUserId(Long userId) { this.userId = userId; }
    public String getUsername() { return username; } public void setUsername(String username) { this.username = username; }
    public String getAction() { return action; } public void setAction(String action) { this.action = action; }
    public String getDetail() { return detail; } public void setDetail(String detail) { this.detail = detail; }
    public String getIp() { return ip; } public void setIp(String ip) { this.ip = ip; }
    public String getTraceId() { return traceId; } public void setTraceId(String traceId) { this.traceId = traceId; }
    public java.time.LocalDateTime getCreatedTime() { return createdTime; } public void setCreatedTime(java.time.LocalDateTime createdTime) { this.createdTime = createdTime; }
}
