package com.enterprise.scaffold.user.infrastructure.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.enterprise.scaffold.user.domain.role.RoleRepository;
import com.enterprise.scaffold.user.domain.role.SysRole;
import com.enterprise.scaffold.user.infrastructure.persistence.dataobject.SysPermissionDO;
import com.enterprise.scaffold.user.infrastructure.persistence.dataobject.SysRoleDO;
import com.enterprise.scaffold.user.infrastructure.persistence.dataobject.SysRolePermissionDO;
import com.enterprise.scaffold.user.infrastructure.persistence.dataobject.SysUserRoleDO;
import com.enterprise.scaffold.user.infrastructure.persistence.mapper.SysPermissionMapper;
import com.enterprise.scaffold.user.infrastructure.persistence.mapper.SysRoleMapper;
import com.enterprise.scaffold.user.infrastructure.persistence.mapper.SysRolePermissionMapper;
import com.enterprise.scaffold.user.infrastructure.persistence.mapper.SysUserRoleMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public class RoleRepositoryImpl implements RoleRepository {
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;

    public RoleRepositoryImpl(SysRoleMapper roleMapper,
                              SysPermissionMapper permissionMapper,
                              SysUserRoleMapper userRoleMapper,
                              SysRolePermissionMapper rolePermissionMapper) {
        this.roleMapper = roleMapper;
        this.permissionMapper = permissionMapper;
        this.userRoleMapper = userRoleMapper;
        this.rolePermissionMapper = rolePermissionMapper;
    }

    @Override
    public List<SysRole> findAll() {
        List<SysRole> list = new ArrayList<SysRole>();
        for (SysRoleDO row : roleMapper.selectList(Wrappers.<SysRoleDO>lambdaQuery().orderByAsc(SysRoleDO::getId))) {
            list.add(toDomain(row));
        }
        return list;
    }

    @Override
    public Optional<SysRole> findById(Long id) {
        return Optional.ofNullable(toDomain(roleMapper.selectById(id)));
    }

    @Override
    public Set<String> findRoleCodesByUserId(Long userId) {
        Set<String> codes = new HashSet<String>();
        List<SysUserRoleDO> links = userRoleMapper.selectList(Wrappers.<SysUserRoleDO>lambdaQuery().eq(SysUserRoleDO::getUserId, userId));
        for (SysUserRoleDO link : links) {
            SysRoleDO role = roleMapper.selectById(link.getRoleId());
            if (role != null) {
                codes.add(role.getRoleCode());
            }
        }
        return codes;
    }

    @Override
    public Set<String> findPermissionCodesByUserId(Long userId) {
        Set<String> codes = new HashSet<String>();
        List<SysUserRoleDO> links = userRoleMapper.selectList(Wrappers.<SysUserRoleDO>lambdaQuery().eq(SysUserRoleDO::getUserId, userId));
        for (SysUserRoleDO link : links) {
            codes.addAll(findPermissionCodesByRoleId(link.getRoleId()));
        }
        return codes;
    }

    @Override
    public Set<String> findPermissionCodesByRoleId(Long roleId) {
        Set<String> codes = new HashSet<String>();
        List<SysRolePermissionDO> links = rolePermissionMapper.selectList(
                Wrappers.<SysRolePermissionDO>lambdaQuery().eq(SysRolePermissionDO::getRoleId, roleId));
        for (SysRolePermissionDO link : links) {
            SysPermissionDO perm = permissionMapper.selectById(link.getPermissionId());
            if (perm != null) {
                codes.add(perm.getPermCode());
            }
        }
        return codes;
    }

    @Override
    @Transactional
    public void replaceUserRoles(Long userId, List<Long> roleIds) {
        userRoleMapper.delete(Wrappers.<SysUserRoleDO>lambdaQuery().eq(SysUserRoleDO::getUserId, userId));
        if (roleIds == null) {
            return;
        }
        for (Long roleId : roleIds) {
            SysUserRoleDO row = new SysUserRoleDO();
            row.setUserId(userId);
            row.setRoleId(roleId);
            userRoleMapper.insert(row);
        }
    }

    @Override
    @Transactional
    public void replaceRolePermissions(Long roleId, List<Long> permissionIds) {
        rolePermissionMapper.delete(Wrappers.<SysRolePermissionDO>lambdaQuery().eq(SysRolePermissionDO::getRoleId, roleId));
        if (permissionIds == null) {
            return;
        }
        for (Long permissionId : permissionIds) {
            SysRolePermissionDO row = new SysRolePermissionDO();
            row.setRoleId(roleId);
            row.setPermissionId(permissionId);
            rolePermissionMapper.insert(row);
        }
    }

    @Override
    public List<PermissionItem> findAllPermissions() {
        List<PermissionItem> list = new ArrayList<PermissionItem>();
        for (SysPermissionDO row : permissionMapper.selectList(Wrappers.<SysPermissionDO>lambdaQuery().orderByAsc(SysPermissionDO::getId))) {
            PermissionItem item = new PermissionItem();
            item.setId(row.getId());
            item.setPermCode(row.getPermCode());
            item.setPermName(row.getPermName());
            list.add(item);
        }
        return list;
    }

    private static SysRole toDomain(SysRoleDO row) {
        if (row == null) {
            return null;
        }
        SysRole role = new SysRole();
        role.setId(row.getId());
        role.setRoleCode(row.getRoleCode());
        role.setRoleName(row.getRoleName());
        role.setRemark(row.getRemark());
        return role;
    }
}
