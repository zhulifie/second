package com.enterprise.scaffold.user.application;

import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.audit.AuditLog;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.trace.TraceContext;
import com.enterprise.scaffold.user.domain.audit.AuditLogRepository;
import com.enterprise.scaffold.user.domain.role.RoleRepository;
import com.enterprise.scaffold.user.domain.user.SysUser;
import com.enterprise.scaffold.user.domain.user.UserRepository;
import com.enterprise.scaffold.user.infrastructure.security.JwtTokenService;
import com.enterprise.scaffold.user.infrastructure.security.LoginLockService;
import com.enterprise.scaffold.user.infrastructure.security.TokenStore;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;

@Service
public class AuthApplicationService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final JwtTokenService jwtTokenService;
    private final TokenStore tokenStore;
    private final LoginLockService loginLockService;
    private final AuditLogRepository auditLogRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthApplicationService(UserRepository userRepository,
                                  RoleRepository roleRepository,
                                  JwtTokenService jwtTokenService,
                                  TokenStore tokenStore,
                                  LoginLockService loginLockService,
                                  AuditLogRepository auditLogRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.jwtTokenService = jwtTokenService;
        this.tokenStore = tokenStore;
        this.loginLockService = loginLockService;
        this.auditLogRepository = auditLogRepository;
    }

    public LoginResult login(String username, String password, String ip) {
        if (username == null || username.trim().isEmpty() || password == null || password.isEmpty()) {
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        if (loginLockService.isLocked(username)) {
            throw new BizException(ErrorCode.LOGIN_LOCKED);
        }
        SysUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> failLogin(username, ip));
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已停用");
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw failLogin(username, ip);
        }
        loginLockService.onSuccess(username);
        LoginUser loginUser = buildLoginUser(user);
        String token = jwtTokenService.createToken(loginUser);
        String jti = jwtTokenService.tokenId(token);
        tokenStore.save(jti, loginUser, jwtTokenService.expireSeconds());
        audit(user.getId(), username, "LOGIN", "登录成功", ip);
        return new LoginResult(token, loginUser);
    }

    public void logout(String token, String ip) {
        if (token == null || token.trim().isEmpty()) {
            return;
        }
        String raw = stripBearer(token);
        try {
            String jti = jwtTokenService.tokenId(raw);
            LoginUser user = tokenStore.get(jti);
            tokenStore.remove(jti);
            if (user != null) {
                audit(user.getUserId(), user.getUsername(), "LOGOUT", "退出登录", ip);
            }
        } catch (Exception ignore) {
            // token 无效时直接忽略
        }
    }

    public LoginUser requireByToken(String token) {
        String raw = stripBearer(token);
        String jti;
        try {
            jti = jwtTokenService.tokenId(raw);
        } catch (Exception ex) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        LoginUser user = tokenStore.get(jti);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        // 与 DB 同步账号状态：种子账号被 V3 禁用、或 mustChange 标志变化后，旧 token 立即受影响，
        // 不能只信 Redis 快照。角色/权限仍取登录快照（重新登录后刷新）。
        SysUser dbUser = userRepository.findById(user.getUserId()).orElse(null);
        if (dbUser == null || dbUser.getStatus() == null || dbUser.getStatus() == 0) {
            tokenStore.remove(jti);
            throw new BizException(ErrorCode.UNAUTHORIZED, "账号已停用");
        }
        user.setMustChangePassword(dbUser.isMustChangePassword());
        user.setSuperAdmin(dbUser.isSuperAdmin());
        return user;
    }

    /**
     * 修改本人密码：校验旧口令与新口令强度，成功后清除 mustChangePassword，
     * 刷新当前会话快照并吊销该用户的其他会话。
     */
    @Transactional
    public void changePassword(LoginUser current, String oldPassword, String newPassword, String authorization, String ip) {
        if (current == null || current.getUserId() == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        SysUser user = userRepository.findById(current.getUserId())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "用户不存在"));
        if (oldPassword == null || oldPassword.isEmpty()
                || !passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "旧密码不正确");
        }
        PasswordPolicy.validate(user.getUsername(), newPassword);
        if (newPassword.equals(oldPassword)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "新密码不能与旧密码相同");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.setUpdatedTime(LocalDateTime.now());
        userRepository.update(user);

        String keepJti = null;
        try {
            keepJti = jwtTokenService.tokenId(stripBearer(authorization));
        } catch (Exception ignore) {
            // 当前 token 解析失败时吊销全部会话，改密结果不受影响
        }
        tokenStore.revokeOtherSessions(user.getId(), keepJti);
        if (keepJti != null) {
            tokenStore.refresh(keepJti, buildLoginUser(user), jwtTokenService.expireSeconds());
        }
        audit(user.getId(), user.getUsername(), "PASSWORD_CHANGE", "修改密码", ip);
    }

    /**
     * 审批处理人资格（供 admin-service 内部调用）：用户存在、启用，
     * 且拥有 approval:operate 权限或是 superAdmin。
     */
    public boolean isEligibleApprovalHandler(Long userId) {
        if (userId == null) {
            return false;
        }
        SysUser user = userRepository.findById(userId).orElse(null);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            return false;
        }
        if (user.isSuperAdmin()) {
            return true;
        }
        return roleRepository.findPermissionCodesByUserId(userId).contains("approval:operate");
    }

    public LoginUser buildLoginUser(SysUser user) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(user.getId());
        loginUser.setUsername(user.getUsername());
        loginUser.setSuperAdmin(user.isSuperAdmin());
        loginUser.setMustChangePassword(user.isMustChangePassword());
        loginUser.setRoles(new HashSet<String>(roleRepository.findRoleCodesByUserId(user.getId())));
        loginUser.setPermissions(new HashSet<String>(roleRepository.findPermissionCodesByUserId(user.getId())));
        return loginUser;
    }

    private BizException failLogin(String username, String ip) {
        loginLockService.onFail(username);
        audit(null, username, "LOGIN_FAIL", "登录失败", ip);
        return new BizException(ErrorCode.LOGIN_FAILED);
    }

    private void audit(Long userId, String username, String action, String detail, String ip) {
        AuditLog log = new AuditLog();
        log.setUserId(userId);
        log.setUsername(username);
        log.setAction(action);
        log.setDetail(detail);
        log.setIp(ip);
        log.setTraceId(TraceContext.currentTraceId());
        log.setCreatedTime(LocalDateTime.now());
        auditLogRepository.save(log);
    }

    private static String stripBearer(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            return token.substring(7).trim();
        }
        return token == null ? "" : token.trim();
    }

    public static class LoginResult {
        private final String token;
        private final LoginUser user;

        public LoginResult(String token, LoginUser user) {
            this.token = token;
            this.user = user;
        }

        public String getToken() { return token; }
        public LoginUser getUser() { return user; }
    }
}
