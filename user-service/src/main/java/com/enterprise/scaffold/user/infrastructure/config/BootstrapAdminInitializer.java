package com.enterprise.scaffold.user.infrastructure.config;

import com.enterprise.scaffold.common.audit.AuditLog;
import com.enterprise.scaffold.common.trace.TraceContext;
import com.enterprise.scaffold.user.application.PasswordPolicy;
import com.enterprise.scaffold.user.domain.audit.AuditLogRepository;
import com.enterprise.scaffold.user.domain.role.RoleRepository;
import com.enterprise.scaffold.user.domain.role.SysRole;
import com.enterprise.scaffold.user.domain.user.SysUser;
import com.enterprise.scaffold.user.domain.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * 首启引导管理员。
 *
 * <p>种子账号仍使用 V1 默认口令时会被 V3 迁移禁用，因此新装/升级后可能没有可用的
 * superAdmin。此时通过环境变量 BOOTSTRAP_ADMIN_USERNAME / BOOTSTRAP_ADMIN_PASSWORD
 * （或配置项 scaffold.bootstrap-admin.username / scaffold.bootstrap-admin.password）注入
 * 一次性引导账号：仅当不存在启用的 superAdmin 且两个值都设置时才创建/恢复该账号，
 * 并置 mustChangePassword=true，首次登录必须改密。</p>
 *
 * <p>已有启用的 superAdmin 时完全不动作（不会用环境变量重置任何人的密码）。
 * 引导成功并改密后应移除这两个环境变量。注意：若填的是已有普通账号，该账号会被
 * 提升为 superAdmin，请只填 预期的管理员账号。</p>
 */
@Component
@Order(10)
public class BootstrapAdminInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminInitializer.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AuditLogRepository auditLogRepository;
    private final String username;
    private final String password;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Autowired
    public BootstrapAdminInitializer(UserRepository userRepository,
                                     RoleRepository roleRepository,
                                     AuditLogRepository auditLogRepository,
                                     @Value("${scaffold.bootstrap-admin.username:${scaffold.bootstrap.admin-username:}}") String username,
                                     @Value("${scaffold.bootstrap-admin.password:${scaffold.bootstrap.admin-password:}}") String password) {
        this(userRepository, roleRepository, auditLogRepository, username, password, true);
    }

    /** 测试用构造：resolveEnv=false 时不回退读环境变量。 */
    BootstrapAdminInitializer(UserRepository userRepository,
                              RoleRepository roleRepository,
                              AuditLogRepository auditLogRepository,
                              String username, String password, boolean resolveEnv) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.auditLogRepository = auditLogRepository;
        this.username = firstNonBlank(username, resolveEnv ? System.getenv("BOOTSTRAP_ADMIN_USERNAME") : null);
        this.password = firstNonBlank(password, resolveEnv ? System.getenv("BOOTSTRAP_ADMIN_PASSWORD") : null);
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsEnabledSuperAdmin()) {
            return;
        }
        if (isBlank(username) || isBlank(password)) {
            log.warn("不存在启用的 superAdmin，且未同时配置 BOOTSTRAP_ADMIN_USERNAME / BOOTSTRAP_ADMIN_PASSWORD，"
                    + "将无人能以管理员身份登录；请注入引导管理员后重启");
            return;
        }
        String name = username.trim();
        if (name.length() > 64 || name.matches(".*\\s.*")) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_USERNAME 不合法（长度<=64 且不能含空白），拒绝启动");
        }
        try {
            PasswordPolicy.validate(name, password);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD 不满足口令强度策略: " + ex.getMessage(), ex);
        }

        Optional<SysUser> existing = userRepository.findByUsername(name);
        SysUser admin;
        if (existing.isPresent()) {
            admin = existing.get();
            admin.setPasswordHash(passwordEncoder.encode(password));
            admin.setStatus(1);
            admin.setSuperAdmin(true);
            admin.setMustChangePassword(true);
            admin.setUpdatedTime(LocalDateTime.now());
            userRepository.update(admin);
            log.warn("已恢复引导管理员账号 username={}，首次登录必须改密；改密后请移除 BOOTSTRAP_ADMIN_* 环境变量", name);
        } else {
            admin = new SysUser();
            admin.setUsername(name);
            admin.setPasswordHash(passwordEncoder.encode(password));
            admin.setNickname(name);
            admin.setStatus(1);
            admin.setSuperAdmin(true);
            admin.setMustChangePassword(true);
            admin.setCreatedTime(LocalDateTime.now());
            admin.setUpdatedTime(LocalDateTime.now());
            userRepository.save(admin);
            log.warn("已创建引导管理员账号 username={}，首次登录必须改密；改密后请移除 BOOTSTRAP_ADMIN_* 环境变量", name);
        }
        ensureAdminRole(admin.getId());

        AuditLog audit = new AuditLog();
        audit.setUserId(admin.getId());
        audit.setUsername(name);
        audit.setAction("BOOTSTRAP_ADMIN");
        audit.setDetail("首启引导创建/恢复管理员（mustChangePassword=true）");
        audit.setTraceId(TraceContext.currentTraceId());
        audit.setCreatedTime(LocalDateTime.now());
        auditLogRepository.save(audit);
    }

    /** 保留账号原有角色，补齐 ADMIN 角色（若存在）。 */
    private void ensureAdminRole(Long userId) {
        Optional<SysRole> adminRole = roleRepository.findByCode("ADMIN");
        if (!adminRole.isPresent()) {
            return;
        }
        Set<Long> roleIds = new LinkedHashSet<Long>(roleRepository.findRoleIdsByUserId(userId));
        if (roleIds.add(adminRole.get().getId())) {
            roleRepository.replaceUserRoles(userId, new ArrayList<Long>(roleIds));
        }
    }

    private static String firstNonBlank(String first, String second) {
        return isBlank(first) ? second : first;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
