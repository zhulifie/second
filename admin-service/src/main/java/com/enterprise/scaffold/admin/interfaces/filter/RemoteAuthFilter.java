package com.enterprise.scaffold.admin.interfaces.filter;

import com.enterprise.scaffold.admin.domain.auth.AuthGateway;
import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.ServiceAuthConstants;
import com.enterprise.scaffold.common.security.UserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

@Component
@Order(50)
public class RemoteAuthFilter extends OncePerRequestFilter {
    private final AuthGateway authGateway;
    private final ObjectMapper objectMapper;

    public RemoteAuthFilter(AuthGateway authGateway, ObjectMapper objectMapper) {
        this.authGateway = authGateway;
        this.objectMapper = objectMapper;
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
            String auth = request.getHeader(ServiceAuthConstants.USER_TOKEN_HEADER);
            if (auth == null || auth.trim().isEmpty()) {
                write(response, ErrorCode.UNAUTHORIZED);
                return;
            }
            LoginUser user = authGateway.currentUser(auth);
            if (user.isMustChangePassword()) {
                // 初始/引导密码未修改前，admin-service 全部接口拒绝访问；
                // 改密走 user-service 的 /api/auth/change-password。
                write(response, ErrorCode.FORBIDDEN, "请先修改初始密码");
                return;
            }
            UserContext.set(user);
            request.setAttribute("USER_TOKEN", auth);
            filterChain.doFilter(request, response);
        } catch (BizException ex) {
            write(response, ex.getErrorCode(), ex.getMessage());
        } finally {
            UserContext.clear();
        }
    }

    private boolean isPublic(String path) {
        return path.equals("/actuator/health")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs")
                || path.equals("/api/crypto/public-key");
    }

    private void write(HttpServletResponse response, ErrorCode code) throws IOException {
        write(response, code, code.getMessage());
    }

    private void write(HttpServletResponse response, ErrorCode code, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), ApiResponse.fail(code, message));
    }
}
