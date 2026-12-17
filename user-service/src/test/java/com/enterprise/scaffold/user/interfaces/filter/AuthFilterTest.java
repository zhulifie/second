package com.enterprise.scaffold.user.interfaces.filter;

import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.user.application.AuthApplicationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * mustChangePassword 限制与内部接口 service-token 校验。令牌为 test-only 占位值。
 */
public class AuthFilterTest {

    private static final String SERVICE_TOKEN = "test-only-service-token-0123456789";

    private AuthApplicationService authService;
    private AuthFilter filter;

    @BeforeEach
    public void setUp() {
        authService = Mockito.mock(AuthApplicationService.class);
        filter = new AuthFilter(authService, new ObjectMapper(), SERVICE_TOKEN);
    }

    private LoginUser user(boolean mustChange) {
        LoginUser user = new LoginUser();
        user.setUserId(1L);
        user.setUsername("bootstrap-admin");
        user.setMustChangePassword(mustChange);
        when(authService.requireByToken("Bearer user-token")).thenReturn(user);
        return user;
    }

    private boolean invoke(String method, String path, boolean withUserToken, String serviceToken) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRequestURI(path);
        if (withUserToken) {
            request.addHeader("Authorization", "Bearer user-token");
        }
        if (serviceToken != null) {
            request.addHeader("X-Service-Token", serviceToken);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        filter.doFilter(request, response, (req, res) -> chained.set(true));
        return chained.get();
    }

    @Test
    public void weakServiceTokenFailsFast() {
        assertThrows(IllegalStateException.class,
                () -> new AuthFilter(authService, new ObjectMapper(), ""));
        assertThrows(IllegalStateException.class,
                () -> new AuthFilter(authService, new ObjectMapper(), "dev-service-token-change-me"));
    }

    @Test
    public void mustChangeUserBlockedFromBusinessApis() throws Exception {
        user(true);
        assertFalse(invoke("GET", "/api/users", true, null));
        assertFalse(invoke("GET", "/api/roles", true, null));
    }

    @Test
    public void mustChangeUserAllowedChangePasswordLogoutAndMe() throws Exception {
        user(true);
        assertTrue(invoke("POST", "/api/auth/change-password", true, null));
        assertTrue(invoke("POST", "/api/auth/logout", true, null));
        assertTrue(invoke("GET", "/api/auth/me", true, null));
    }

    @Test
    public void normalUserNotRestricted() throws Exception {
        user(false);
        assertTrue(invoke("GET", "/api/users", true, null));
    }

    @Test
    public void approvalHandlerInternalApiRequiresServiceTokenOnly() throws Exception {
        // 带 service-token、无用户 token：放行（服务间调用）
        assertTrue(invoke("GET", "/internal/auth/approval-handler/10", false, SERVICE_TOKEN));
        // 无 service-token 或错误 token：拒绝
        assertFalse(invoke("GET", "/internal/auth/approval-handler/10", false, null));
        assertFalse(invoke("GET", "/internal/auth/approval-handler/10", false, "wrong-test-only-token-0123456789"));
    }

    @Test
    public void internalCurrentStillRequiresBothTokens() throws Exception {
        user(false);
        assertFalse(invoke("GET", "/internal/auth/current", true, null));
        assertTrue(invoke("GET", "/internal/auth/current", true, SERVICE_TOKEN));
    }
}
