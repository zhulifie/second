package com.enterprise.scaffold.user.application;

import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.user.domain.audit.AuditLogRepository;
import com.enterprise.scaffold.user.domain.role.RoleRepository;
import com.enterprise.scaffold.user.domain.user.SysUser;
import com.enterprise.scaffold.user.domain.user.UserRepository;
import com.enterprise.scaffold.user.infrastructure.security.JwtTokenService;
import com.enterprise.scaffold.user.infrastructure.security.LoginLockService;
import com.enterprise.scaffold.user.infrastructure.security.TokenStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 改密流程与审批处理人资格校验。口令均为 test-only 占位值。 */
public class AuthChangePasswordTest {

    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private TokenStore tokenStore;
    private AuthApplicationService authService;
    private SysUser user;
    private LoginUser current;

    @BeforeEach
    public void setUp() {
        userRepository = Mockito.mock(UserRepository.class);
        roleRepository = Mockito.mock(RoleRepository.class);
        tokenStore = Mockito.mock(TokenStore.class);
        JwtTokenService jwt = Mockito.mock(JwtTokenService.class);
        when(jwt.tokenId("current-token")).thenReturn("jti-current");
        when(jwt.expireSeconds()).thenReturn(7200L);
        authService = new AuthApplicationService(userRepository, roleRepository, jwt, tokenStore,
                Mockito.mock(LoginLockService.class), Mockito.mock(AuditLogRepository.class));

        user = new SysUser();
        user.setId(1L);
        user.setUsername("bootstrap-admin");
        user.setPasswordHash(new BCryptPasswordEncoder().encode("OldTestOnly@123"));
        user.setStatus(1);
        user.setSuperAdmin(true);
        user.setMustChangePassword(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(roleRepository.findRoleCodesByUserId(anyLong())).thenReturn(Collections.<String>emptySet());
        when(roleRepository.findPermissionCodesByUserId(anyLong())).thenReturn(Collections.<String>emptySet());

        current = new LoginUser();
        current.setUserId(1L);
        current.setUsername("bootstrap-admin");
        current.setMustChangePassword(true);
    }

    @Test
    public void wrongOldPasswordRejected() {
        BizException ex = assertThrows(BizException.class, () -> authService.changePassword(
                current, "WrongTestOnly@123", "NewTestOnly@456", "Bearer current-token", "127.0.0.1"));
        assertEquals(ErrorCode.BAD_REQUEST, ex.getErrorCode());
        verify(userRepository, never()).update(any(SysUser.class));
    }

    @Test
    public void weakAndTooLongNewPasswordRejected() {
        assertEquals(ErrorCode.BAD_REQUEST, assertThrows(BizException.class, () -> authService.changePassword(
                current, "OldTestOnly@123", "weak", "Bearer current-token", "127.0.0.1")).getErrorCode());
        StringBuilder tooLong = new StringBuilder("Aa1!");
        for (int i = 0; i < 80; i++) {
            tooLong.append('x');
        }
        assertEquals(ErrorCode.BAD_REQUEST, assertThrows(BizException.class, () -> authService.changePassword(
                current, "OldTestOnly@123", tooLong.toString(), "Bearer current-token", "127.0.0.1")).getErrorCode());
        assertEquals(ErrorCode.BAD_REQUEST, assertThrows(BizException.class, () -> authService.changePassword(
                current, "OldTestOnly@123", "OldTestOnly@123", "Bearer current-token", "127.0.0.1")).getErrorCode());
        verify(userRepository, never()).update(any(SysUser.class));
    }

    @Test
    public void changePasswordClearsMustChangeAndRevokesOtherSessions() {
        authService.changePassword(current, "OldTestOnly@123", "NewTestOnly@456",
                "Bearer current-token", "127.0.0.1");

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userRepository).update(captor.capture());
        assertFalse(captor.getValue().isMustChangePassword());
        assertTrue(new BCryptPasswordEncoder().matches("NewTestOnly@456", captor.getValue().getPasswordHash()));
        // 吊销其他会话、保留并刷新当前会话
        verify(tokenStore).revokeOtherSessions(eq(1L), eq("jti-current"));
        ArgumentCaptor<LoginUser> snapshot = ArgumentCaptor.forClass(LoginUser.class);
        verify(tokenStore).refresh(eq("jti-current"), snapshot.capture(), eq(7200L));
        assertFalse(snapshot.getValue().isMustChangePassword());
    }

    // ---------- isEligibleApprovalHandler ----------

    private SysUser handler(long id, int status, boolean superAdmin) {
        SysUser handler = new SysUser();
        handler.setId(id);
        handler.setUsername("handler" + id);
        handler.setStatus(status);
        handler.setSuperAdmin(superAdmin);
        when(userRepository.findById(id)).thenReturn(Optional.of(handler));
        return handler;
    }

    @Test
    public void eligibleWhenEnabledWithApprovalOperate() {
        handler(10L, 1, false);
        when(roleRepository.findPermissionCodesByUserId(10L))
                .thenReturn(new HashSet<String>(Collections.singletonList("approval:operate")));
        assertTrue(authService.isEligibleApprovalHandler(10L));
    }

    @Test
    public void eligibleWhenEnabledSuperAdmin() {
        handler(11L, 1, true);
        assertTrue(authService.isEligibleApprovalHandler(11L));
    }

    @Test
    public void notEligibleWhenDisabledMissingOrNoPermission() {
        handler(12L, 0, false);
        when(roleRepository.findPermissionCodesByUserId(12L))
                .thenReturn(new HashSet<String>(Collections.singletonList("approval:operate")));
        assertFalse(authService.isEligibleApprovalHandler(12L), "禁用用户不能做审批处理人");

        handler(13L, 1, false);
        when(roleRepository.findPermissionCodesByUserId(13L))
                .thenReturn(new HashSet<String>(Collections.singletonList("user:view")));
        assertFalse(authService.isEligibleApprovalHandler(13L), "无 approval:operate 不能做审批处理人");

        when(userRepository.findById(99L)).thenReturn(Optional.<SysUser>empty());
        assertFalse(authService.isEligibleApprovalHandler(99L));
        assertFalse(authService.isEligibleApprovalHandler(null));
    }
}
