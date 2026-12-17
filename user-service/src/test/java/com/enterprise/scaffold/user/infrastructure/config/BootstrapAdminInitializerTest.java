package com.enterprise.scaffold.user.infrastructure.config;

import com.enterprise.scaffold.user.domain.audit.AuditLogRepository;
import com.enterprise.scaffold.user.domain.role.RoleRepository;
import com.enterprise.scaffold.user.domain.role.SysRole;
import com.enterprise.scaffold.user.domain.user.SysUser;
import com.enterprise.scaffold.user.domain.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 首启引导管理员：仅在无启用 superAdmin 且环境变量齐全时创建/恢复。口令为 test-only。 */
public class BootstrapAdminInitializerTest {

    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private AuditLogRepository auditRepository;

    @BeforeEach
    public void setUp() {
        userRepository = Mockito.mock(UserRepository.class);
        roleRepository = Mockito.mock(RoleRepository.class);
        auditRepository = Mockito.mock(AuditLogRepository.class);
        SysRole adminRole = new SysRole();
        adminRole.setId(1L);
        adminRole.setRoleCode("ADMIN");
        when(roleRepository.findByCode("ADMIN")).thenReturn(Optional.of(adminRole));
        when(roleRepository.findRoleIdsByUserId(anyLong())).thenReturn(Collections.<Long>emptySet());
        when(userRepository.save(any(SysUser.class))).thenAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            user.setId(500L);
            return user;
        });
    }

    private BootstrapAdminInitializer initializer(String username, String password) {
        return new BootstrapAdminInitializer(userRepository, roleRepository, auditRepository,
                username, password, false);
    }

    @Test
    public void doesNothingWhenEnabledSuperAdminExists() {
        when(userRepository.existsEnabledSuperAdmin()).thenReturn(true);
        initializer("bootstrap-admin", "BootTestOnly@123").run(null);
        verify(userRepository, never()).save(any(SysUser.class));
        verify(userRepository, never()).update(any(SysUser.class));
    }

    @Test
    public void doesNothingWhenEnvNotConfigured() {
        when(userRepository.existsEnabledSuperAdmin()).thenReturn(false);
        initializer("", "").run(null);
        initializer("bootstrap-admin", "").run(null);
        verify(userRepository, never()).save(any(SysUser.class));
        verify(userRepository, never()).update(any(SysUser.class));
    }

    @Test
    public void createsBootstrapAdminWithMustChangePassword() {
        when(userRepository.existsEnabledSuperAdmin()).thenReturn(false);
        when(userRepository.findByUsername("bootstrap-admin")).thenReturn(Optional.<SysUser>empty());

        initializer("bootstrap-admin", "BootTestOnly@123").run(null);

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userRepository).save(captor.capture());
        SysUser created = captor.getValue();
        assertEquals(Integer.valueOf(1), created.getStatus());
        assertTrue(created.isSuperAdmin());
        assertTrue(created.isMustChangePassword());
        assertTrue(new BCryptPasswordEncoder().matches("BootTestOnly@123", created.getPasswordHash()));
        verify(roleRepository).replaceUserRoles(eq(500L), eq(Collections.singletonList(1L)));
    }

    @Test
    public void restoresDisabledSeedAdminPreservingRoles() {
        when(userRepository.existsEnabledSuperAdmin()).thenReturn(false);
        SysUser seed = new SysUser();
        seed.setId(1L);
        seed.setUsername("admin");
        seed.setNickname("超级管理员");
        seed.setStatus(0);
        seed.setSuperAdmin(true);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(seed));
        when(roleRepository.findRoleIdsByUserId(1L))
                .thenReturn(new HashSet<Long>(Collections.singletonList(1L)));

        initializer("admin", "BootTestOnly@123").run(null);

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userRepository).update(captor.capture());
        assertEquals(Integer.valueOf(1), captor.getValue().getStatus());
        assertTrue(captor.getValue().isMustChangePassword());
        assertTrue(new BCryptPasswordEncoder().matches("BootTestOnly@123", captor.getValue().getPasswordHash()));
        // 已有 ADMIN 角色时不重复分配
        verify(roleRepository, never()).replaceUserRoles(anyLong(), anyList());
    }

    @Test
    public void weakBootstrapPasswordFailsFast() {
        when(userRepository.existsEnabledSuperAdmin()).thenReturn(false);
        assertThrows(IllegalStateException.class, () -> initializer("bootstrap-admin", "weak").run(null));
        verify(userRepository, never()).save(any(SysUser.class));
    }
}
