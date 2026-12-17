package com.enterprise.scaffold.user.interfaces.filter;

import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.crypto.SecretPolicy;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.ServiceAuthConstants;
import com.enterprise.scaffold.common.security.UserContext;
import com.enterprise.scaffold.user.application.AuthApplicationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

@Component
@Order(50)
public class AuthFilter extends OncePerRequestFilter {
    private final AuthApplicationService authApplicationService;
    private final ObjectMapper objectMapper;
    private final String serviceToken;
    private final Set<String> publicPaths;

    public AuthFilter(AuthApplicationService authApplicationService,
                      ObjectMapper objectMapper,
                      @Value("${scaffold.service-token:}") String serviceToken) {
        this.authApplicationService = authApplicationService;
        this.objectMapper = objectMapper;
        // fail-fast：service-token 为空/过短/已知开发默认值时拒绝启动。
        this.serviceToken = SecretPolicy.requireServiceToken(serviceToken);
        this.publicPaths = new HashSet<String>(Arrays.asList(
                "/api/auth/login",
                "/api/crypto/public-key",
                "/actuator/health",
                "/v3/api-docs",
                "/swagger-ui",
                "/swagger-ui.html"
        ));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        try {
            if (isPublic(path)) {
                filterChain.doFilter(request, response);
                return;
            }
            // 内部接口必须带服务凭证
            if (path.startsWith("/internal/")) {
                String incoming = request.getHeader(ServiceAuthConstants.SERVICE_TOKEN_HEADER);
                if (!serviceToken.equals(incoming)) {
                    write(response, ErrorCode.SERVICE_AUTH_FAILED);
                    return;
                }
                if (isServiceOnlyPath(path)) {
                    // 仅服务间调用的内部接口（如审批处理人资格校验）不要求用户 token，
                    // 但上面的 service-token 校验不可省。
                    filterChain.doFilter(request, response);
                    return;
                }
            }
            String auth = request.getHeader(ServiceAuthConstants.USER_TOKEN_HEADER);
            if (auth == null || auth.trim().isEmpty()) {
                write(response, ErrorCode.UNAUTHORIZED);
                return;
            }
            LoginUser user;
            try {
                user = authApplicationService.requireByToken(auth);
            } catch (com.enterprise.scaffold.common.api.BizException ex) {
                write(response, ex.getErrorCode(), ex.getMessage());
                return;
            }
            if (user.isMustChangePassword() && !path.startsWith("/internal/")
                    && !isAllowedForMustChange(request.getMethod(), path)) {
                write(response, ErrorCode.FORBIDDEN, "请先修改初始密码");
                return;
            }
            UserContext.set(user);
            filterChain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
    }

    /** mustChangePassword 用户仅可访问：改密、登出、当前用户。 */
    private boolean isAllowedForMustChange(String method, String path) {
        return ("POST".equalsIgnoreCase(method) && "/api/auth/change-password".equals(path))
                || ("POST".equalsIgnoreCase(method) && "/api/auth/logout".equals(path))
                || ("GET".equalsIgnoreCase(method) && "/api/auth/me".equals(path));
    }

    private boolean isServiceOnlyPath(String path) {
        return path.startsWith("/internal/auth/approval-handler/");
    }

    private boolean isPublic(String path) {
        for (String p : publicPaths) {
            if (path.equals(p) || path.startsWith(p + "/") || path.startsWith(p)) {
                if (p.equals("/swagger-ui") || p.equals("/v3/api-docs") || p.equals("/actuator/health") || path.equals(p) || path.startsWith("/swagger-ui")) {
                    return true;
                }
                if (path.equals(p)) {
                    return true;
                }
            }
        }
        return path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs") || path.equals("/actuator/health");
    }

    private void write(HttpServletResponse response, ErrorCode code) throws IOException {
        write(response, code, code.getMessage());
    }

    private void write(HttpServletResponse response, ErrorCode code, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), ApiResponse.fail(code, message));
    }
}
