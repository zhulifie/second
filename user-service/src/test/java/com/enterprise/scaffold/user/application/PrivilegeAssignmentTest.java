package com.enterprise.scaffold.user.application;

import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.UserContext;
import com.enterprise.scaffold.user.domain.audit.AuditLogRepository;
import com.enterprise.scaffold.user.domain.role.RoleRepository;
import com.enterprise.scaffold.user.domain.role.SysRole;
import com.enterprise.scaffold.user.domain.user.SysUser;
import com.enterprise.scaffold.user.domain.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 防提权：非 superAdmin 只能分配自身角色/权限子集；不能改自己角色；
 * 不能给自身所属角色加权；null/重复/不存在 id 明确报错；空数组显式表示清空。
 * 口令为 test-only 占位值。
 */
public class PrivilegeAssignmentTest {

    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private UserApplicationService userService;
    private RoleApplicationService roleService;

    private static SysRole role(long id, String code) {
        SysRole role = new SysRole();
        role.setId(id);
        role.setRoleCode(code);
        return role;
    }

    private static RoleRepository.PermissionItem perm(long id, String code) {
        RoleRepository.PermissionItem item = new RoleRepository.PermissionItem();
        item.setId(id);
        item.setPermCode(code);
        return item;
    }

    private static LoginUser operator(boolean superAdmin) {
        LoginUser user = new LoginUser();
        user.setUserId(100L);
        user.setUsername("operator");
        user.setSuperAdmin(superAdmin);
        return user;
    }

    @BeforeEach
    public void setUp() {
        userRepository = Mockito.mock(UserRepository.class);
        roleRepository = Mockito.mock(RoleRepository.class);
        AuditLogRepository audit = Mockito.mock(AuditLogRepository.class);
        userService = new UserApplicationService(userRepository, roleRepository, audit,
                Mockito.mock(StringRedisTemplate.class));
        roleService = new RoleApplicationService(roleRepository, audit);

        // 角色 1=ADMIN 2=USER 3=AUDITOR；权限 10/11/12
        when(roleRepository.findAll()).thenReturn(Arrays.asList(role(1, "ADMIN"), role(2, "USER"), role(3, "AUDITOR")));
        when(roleRepository.findAllPermissions()).thenReturn(Arrays.asList(
                perm(10, "user:view"), perm(11, "role:assign"), perm(12, "approval:operate")));
        // 操作者(100) 只拥有角色 2、权限 10
        when(roleRepository.findRoleIdsByUserId(100L)).thenReturn(new HashSet<Long>(Collections.singletonList(2L)));
        when(roleRepository.findPermissionIdsByUserId(100L)).thenReturn(new HashSet<Long>(Collections.singletonList(10L)));
        when(roleRepository.findById(anyLong())).thenAnswer(invocation -> {
            Long id = invocation.getArgument(0);
            return (id == 1L || id == 2L || id == 3L) ? Optional.of(role(id, "R" + id)) : Optional.<SysRole>empty();
        });
        when(roleRepository.findPermissionIdsByRoleId(2L)).thenReturn(new HashSet<Long>(Collections.singletonList(10L)));

        SysUser target = new SysUser();
        target.setId(200L);
        target.setUsername("target");
        target.setStatus(1);
        when(userRepository.findById(200L)).thenReturn(Optional.of(target));
        when(userRepository.findByUsername(any())).thenReturn(Optional.<SysUser>empty());
        when(userRepository.save(any(SysUser.class))).thenAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            user.setId(201L);
            return user;
        });
        when(roleRepository.findRoleCodesByUserId(anyLong())).thenReturn(Collections.<String>emptySet());
        UserContext.set(operator(false));
    }

    @AfterEach
    public void tearDown() {
        UserContext.clear();
    }

    private static List<Long> ids(Long... values) {
        return new ArrayList<Long>(Arrays.asList(values));
    }

    // ---------- 创建用户分配角色 ----------

    @Test
    public void createUserCannotAssignRoleOperatorDoesNotOwn() {
        BizException ex = assertThrows(BizException.class, () -> userService.create(
                "newbie", "TestOnly@12345", "新人", null, null, ids(1L)));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        verify(userRepository, never()).save(any(SysUser.class));
    }

    @Test
    public void createUserWithOwnedRoleSubsetOk() {
        userService.create("newbie", "TestOnly@12345", "新人", null, null, ids(2L));
        verify(roleRepository).replaceUserRoles(eq(201L), eq(ids(2L)));
    }

    @Test
    public void createUserNullRoleIdsIsBadRequestNotSilentClear() {
        BizException ex = assertThrows(BizException.class, () -> userService.create(
                "newbie", "TestOnly@12345", "新人", null, null, null));
        assertEquals(ErrorCode.BAD_REQUEST, ex.getErrorCode());
        verify(userRepository, never()).save(any(SysUser.class));
    }

    @Test
    public void createUserEmptyRoleIdsExplicitlyMeansNoRoles() {
        userService.create("newbie", "TestOnly@12345", "新人", null, null, ids());
        verify(roleRepository).replaceUserRoles(eq(201L), eq(ids()));
    }

    @Test
    public void createUserDuplicateAndUnknownRoleIdsRejected() {
        assertEquals(ErrorCode.BAD_REQUEST, assertThrows(BizException.class, () -> userService.create(
                "a", "TestOnly@12345", "甲", null, null, ids(2L, 2L))).getErrorCode());
        assertEquals(ErrorCode.BAD_REQUEST, assertThrows(BizException.class, () -> userService.create(
                "b", "TestOnly@12345", "乙", null, null, ids(99L))).getErrorCode());
        verify(userRepository, never()).save(any(SysUser.class));
    }

    @Test
    public void superAdminCanAssignAnyExistingRoleOnCreate() {
        UserContext.set(operator(true));
        userService.create("newbie", "TestOnly@12345", "新人", null, null, ids(1L, 3L));
        verify(roleRepository).replaceUserRoles(eq(201L), eq(ids(1L, 3L)));
    }

    // ---------- assignRoles ----------

    @Test
    public void cannotChangeOwnRoles() {
        BizException ex = assertThrows(BizException.class, () -> userService.assignRoles(100L, ids(2L)));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        verify(roleRepository, never()).replaceUserRoles(anyLong(), anyList());
    }

    @Test
    public void cannotChangeSuperAdminRoles() {
        SysUser superTarget = new SysUser();
        superTarget.setId(300L);
        superTarget.setUsername("root-admin");
        superTarget.setStatus(1);
        superTarget.setSuperAdmin(true);
        when(userRepository.findById(300L)).thenReturn(Optional.of(superTarget));
        BizException ex = assertThrows(BizException.class, () -> userService.assignRoles(300L, ids()));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        verify(roleRepository, never()).replaceUserRoles(anyLong(), anyList());
    }

    @Test
    public void cannotChangeAdminRolePermissions() {
        when(roleRepository.findById(1L)).thenReturn(Optional.of(role(1, "ADMIN")));
        BizException ex = assertThrows(BizException.class, () -> roleService.assignPermissions(1L, ids()));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        verify(roleRepository, never()).replaceRolePermissions(anyLong(), anyList());
    }

    @Test
    public void assignRolesBeyondOwnSubsetForbidden() {
        BizException ex = assertThrows(BizException.class, () -> userService.assignRoles(200L, ids(1L)));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        verify(roleRepository, never()).replaceUserRoles(anyLong(), anyList());
    }

    @Test
    public void assignRolesNullDuplicateUnknownRejectedEmptyClears() {
        assertEquals(ErrorCode.BAD_REQUEST,
                assertThrows(BizException.class, () -> userService.assignRoles(200L, null)).getErrorCode());
        assertEquals(ErrorCode.BAD_REQUEST,
                assertThrows(BizException.class, () -> userService.assignRoles(200L, ids(2L, 2L))).getErrorCode());
        assertEquals(ErrorCode.BAD_REQUEST,
                assertThrows(BizException.class, () -> userService.assignRoles(200L, ids(99L))).getErrorCode());
        // 显式空数组 = 清空角色，允许
        userService.assignRoles(200L, ids());
        verify(roleRepository).replaceUserRoles(eq(200L), eq(ids()));
    }

    // ---------- assignPermissions ----------

    @Test
    public void assignPermissionsBeyondOwnSubsetForbidden() {
        // 角色 3 不是操作者所属角色，但权限 11 不是操作者拥有的
        BizException ex = assertThrows(BizException.class, () -> roleService.assignPermissions(3L, ids(11L)));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        verify(roleRepository, never()).replaceRolePermissions(anyLong(), anyList());
    }

    @Test
    public void cannotAddPermissionsToOwnRole() {
        // 操作者属于角色 2 且经其他途径拥有权限 11 时，也不能给角色 2 新增 11
        when(roleRepository.findPermissionIdsByUserId(100L))
                .thenReturn(new HashSet<Long>(Arrays.asList(10L, 11L)));
        BizException ex = assertThrows(BizException.class, () -> roleService.assignPermissions(2L, ids(10L, 11L)));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        verify(roleRepository, never()).replaceRolePermissions(anyLong(), anyList());
    }

    @Test
    public void removingPermissionsFromOwnRoleAllowed() {
        roleService.assignPermissions(2L, ids());
        verify(roleRepository).replaceRolePermissions(eq(2L), eq(ids()));
    }

    @Test
    public void assignPermissionsNullDuplicateUnknownRejected() {
        assertEquals(ErrorCode.BAD_REQUEST,
                assertThrows(BizException.class, () -> roleService.assignPermissions(3L, null)).getErrorCode());
        assertEquals(ErrorCode.BAD_REQUEST,
                assertThrows(BizException.class, () -> roleService.assignPermissions(3L, ids(10L, 10L))).getErrorCode());
        assertEquals(ErrorCode.BAD_REQUEST,
                assertThrows(BizException.class, () -> roleService.assignPermissions(3L, ids(99L))).getErrorCode());
        verify(roleRepository, never()).replaceRolePermissions(anyLong(), anyList());
    }

    @Test
    public void superAdminCanAssignAnyExistingPermissions() {
        UserContext.set(operator(true));
        roleService.assignPermissions(2L, ids(10L, 11L, 12L));
        verify(roleRepository).replaceRolePermissions(eq(2L), eq(ids(10L, 11L, 12L)));
    }
}
