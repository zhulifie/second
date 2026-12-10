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
                          @Value("${scaffold.service-token:dev-service-token-change-me}") String serviceToken,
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
}
