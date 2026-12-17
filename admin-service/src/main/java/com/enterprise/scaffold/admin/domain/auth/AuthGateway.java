package com.enterprise.scaffold.admin.domain.auth;

import com.enterprise.scaffold.common.security.LoginUser;

public interface AuthGateway {
    LoginUser currentUser(String authorization);

    /**
     * 审批处理人资格校验：目标用户存在、启用且拥有 approval:operate 权限（或 superAdmin）
     * 时返回 true。审批流指定/流转处理人前应调用此方法做服务端校验，不能只信前端传入的 userId。
     */
    boolean isEligibleApprovalHandler(Long userId);
}
