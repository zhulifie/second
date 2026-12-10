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
        if (loginLockService.isLocked(username)) {
            throw new BizException(ErrorCode.LOGIN_LOCKED);
        }
        SysUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> failLogin(username, ip));
        if (user.getStatus() != null && user.getStatus() == 0) {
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
        return user;
    }

    public LoginUser buildLoginUser(SysUser user) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(user.getId());
        loginUser.setUsername(user.getUsername());
        loginUser.setSuperAdmin(user.isSuperAdmin());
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
