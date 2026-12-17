package com.enterprise.scaffold.admin.infrastructure.client;

import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.http.OkHttpSupport;
import com.enterprise.scaffold.common.security.LoginUser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import com.enterprise.scaffold.admin.domain.auth.AuthGateway;
import org.springframework.stereotype.Component;

@Component
public class UserAuthClient implements AuthGateway {
    private final OkHttpSupport http;
    private final String baseUrl;

    public UserAuthClient(ObjectMapper objectMapper,
                          @Value("${scaffold.user-service.base-url:http://127.0.0.1:8081}") String baseUrl,
                          @Value("${scaffold.service-token:}") String serviceToken,
                          @Value("${scaffold.http.connect-timeout-ms:3000}") long connectTimeoutMs,
                          @Value("${scaffold.http.read-timeout-ms:5000}") long readTimeoutMs) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.http = new OkHttpSupport(objectMapper, serviceToken, connectTimeoutMs, readTimeoutMs);
    }

    public LoginUser currentUser(String authorization) {
        ApiResponse<LoginUser> response = http.get(
                baseUrl + "/internal/auth/current",
                authorization,
                new TypeReference<ApiResponse<LoginUser>>() { });
        if (response == null || response.getCode() != ErrorCode.SUCCESS.getCode() || response.getData() == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED,
                    response == null ? "鉴权失败" : response.getMessage());
        }
        return response.getData();
    }

    @Override
    public boolean isEligibleApprovalHandler(Long userId) {
        if (userId == null) {
            return false;
        }
        // 内部接口：OkHttpSupport 自动带 X-Service-Token，不带用户 token、不带跳过加密头；
        // /internal/ 路径在加密过滤器中固定排除。远程调用异常时 OkHttpSupport 抛业务异常，
        // 即 fail-closed（宁可拒绝指定处理人，也不放行未校验的 userId）。
        ApiResponse<Boolean> response = http.get(
                baseUrl + "/internal/auth/approval-handler/" + userId,
                null,
                new TypeReference<ApiResponse<Boolean>>() { });
        return response != null
                && response.getCode() == ErrorCode.SUCCESS.getCode()
                && Boolean.TRUE.equals(response.getData());
    }
}
