package com.enterprise.scaffold.user.application;

import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.user.domain.role.RoleRepository;
import com.enterprise.scaffold.user.domain.role.SysRole;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 角色/权限分配的防提权校验，创建用户、assignRoles、assignPermissions 共用。
 *
 * <ul>
 *   <li>字段缺失（null）是参数错误，绝不静默当作清空；显式传空数组 [] 才表示清空/不分配。</li>
 *   <li>列表内含 null、重复 id、不存在的 id 都是明确的 BAD_REQUEST。</li>
 *   <li>非 superAdmin 只能分配自身拥有的角色/权限的子集；superAdmin 不受子集限制
 *       （但仍受存在性/重复/null 校验）。</li>
 * </ul>
 */
final class PrivilegeGuard {

    private PrivilegeGuard() {
    }

    /** 结构校验：null/含 null/重复 -> BAD_REQUEST；空数组合法（表示清空）。返回去重保序集合。 */
    static Set<Long> validateIdList(List<Long> ids, String fieldName) {
        if (ids == null) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    fieldName + " 不能为空（字段缺失）；如需清空请显式传空数组 []");
        }
        Set<Long> result = new LinkedHashSet<Long>();
        for (Long id : ids) {
            if (id == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, fieldName + " 不能包含空值");
            }
            if (!result.add(id)) {
                throw new BizException(ErrorCode.BAD_REQUEST, fieldName + " 包含重复 id: " + id);
            }
        }
        return result;
    }

    /** 校验待分配角色：必须全部存在，且（非 superAdmin 时）是操作者自身角色的子集。 */
    static Set<Long> validateAssignableRoles(LoginUser operator, List<Long> roleIds, RoleRepository roleRepository) {
        Set<Long> ids = validateIdList(roleIds, "roleIds");
        if (ids.isEmpty()) {
            return ids;
        }
        Set<Long> existing = new HashSet<Long>();
        for (SysRole role : roleRepository.findAll()) {
            existing.add(role.getId());
        }
        for (Long id : ids) {
            if (!existing.contains(id)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "角色不存在: " + id);
            }
        }
        if (!operator.isSuperAdmin()) {
            Set<Long> own = roleRepository.findRoleIdsByUserId(operator.getUserId());
            if (!own.containsAll(ids)) {
                throw new BizException(ErrorCode.FORBIDDEN, "只能分配自身拥有的角色");
            }
        }
        return ids;
    }

    /** 校验待分配权限：必须全部存在，且（非 superAdmin 时）是操作者自身权限的子集。 */
    static Set<Long> validateAssignablePermissions(LoginUser operator, List<Long> permissionIds,
                                                    RoleRepository roleRepository) {
        Set<Long> ids = validateIdList(permissionIds, "permissionIds");
        if (ids.isEmpty()) {
            return ids;
        }
        Set<Long> existing = new HashSet<Long>();
        for (RoleRepository.PermissionItem item : roleRepository.findAllPermissions()) {
            existing.add(item.getId());
        }
        for (Long id : ids) {
            if (!existing.contains(id)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "权限不存在: " + id);
            }
        }
        if (!operator.isSuperAdmin()) {
            Set<Long> own = roleRepository.findPermissionIdsByUserId(operator.getUserId());
            if (!own.containsAll(ids)) {
                throw new BizException(ErrorCode.FORBIDDEN, "只能分配自身拥有的权限");
            }
        }
        return ids;
    }
}
