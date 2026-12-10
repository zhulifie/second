package com.enterprise.scaffold.user.interfaces.filter;

import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.api.ErrorCode;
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
        this.serviceToken = serviceToken;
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
                if (serviceToken == null || serviceToken.isEmpty() || !serviceToken.equals(incoming)) {
                    write(response, ErrorCode.SERVICE_AUTH_FAILED);
                    return;
                }
            }
            String auth = request.getHeader(ServiceAuthConstants.USER_TOKEN_HEADER);
            if (auth == null || auth.trim().isEmpty()) {
                write(response, ErrorCode.UNAUTHORIZED);
                return;
            }
            LoginUser user = authApplicationService.requireByToken(auth);
            UserContext.set(user);
            filterChain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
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
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), ApiResponse.fail(code));
    }
}
