package com.enterprise.scaffold.user.infrastructure.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprise.scaffold.user.domain.user.SysUser;
import com.enterprise.scaffold.user.domain.user.UserRepository;
import com.enterprise.scaffold.user.infrastructure.persistence.dataobject.SysUserDO;
import com.enterprise.scaffold.user.infrastructure.persistence.mapper.SysUserMapper;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class UserRepositoryImpl implements UserRepository {
    private final SysUserMapper userMapper;

    public UserRepositoryImpl(SysUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public Optional<SysUser> findByUsername(String username) {
        LambdaQueryWrapper<SysUserDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(SysUserDO::getUsername, username);
        return Optional.ofNullable(toDomain(userMapper.selectOne(wrapper)));
    }

    @Override
    public Optional<SysUser> findById(Long id) {
        return Optional.ofNullable(toDomain(userMapper.selectById(id)));
    }

    @Override
    public long count(String usernameLike) {
        return userMapper.selectCount(likeWrapper(usernameLike));
    }

    @Override
    public List<SysUser> page(String usernameLike, int pageNo, int pageSize) {
        Page<SysUserDO> page = userMapper.selectPage(new Page<SysUserDO>(pageNo, pageSize, false),
                likeWrapper(usernameLike).orderByAsc(SysUserDO::getId));
        List<SysUser> list = new ArrayList<SysUser>();
        for (SysUserDO row : page.getRecords()) {
            list.add(toDomain(row));
        }
        return list;
    }

    @Override
    public SysUser save(SysUser user) {
        SysUserDO row = toDo(user);
        userMapper.insert(row);
        user.setId(row.getId());
        return user;
    }

    @Override
    public void update(SysUser user) {
        userMapper.updateById(toDo(user));
    }

    @Override
    public boolean existsEnabledSuperAdmin() {
        LambdaQueryWrapper<SysUserDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(SysUserDO::getSuperAdmin, 1).eq(SysUserDO::getStatus, 1);
        Number count = userMapper.selectCount(wrapper);
        return count != null && count.longValue() > 0;
    }

    private LambdaQueryWrapper<SysUserDO> likeWrapper(String usernameLike) {
        LambdaQueryWrapper<SysUserDO> wrapper = Wrappers.lambdaQuery();
        if (usernameLike != null && !usernameLike.trim().isEmpty()) {
            wrapper.like(SysUserDO::getUsername, usernameLike.trim());
        }
        return wrapper;
    }

    private static SysUser toDomain(SysUserDO row) {
        if (row == null) {
            return null;
        }
        SysUser user = new SysUser();
        user.setId(row.getId());
        user.setUsername(row.getUsername());
        user.setPasswordHash(row.getPasswordHash());
        user.setNickname(row.getNickname());
        user.setMobile(row.getMobile());
        user.setEmail(row.getEmail());
        user.setStatus(row.getStatus());
        user.setSuperAdmin(row.getSuperAdmin() != null && row.getSuperAdmin() == 1);
        user.setMustChangePassword(row.getMustChangePassword() != null && row.getMustChangePassword() == 1);
        user.setCreatedTime(row.getCreatedTime());
        user.setUpdatedTime(row.getUpdatedTime());
        return user;
    }

    private static SysUserDO toDo(SysUser user) {
        SysUserDO row = new SysUserDO();
        row.setId(user.getId());
        row.setUsername(user.getUsername());
        row.setPasswordHash(user.getPasswordHash());
        row.setNickname(user.getNickname());
        row.setMobile(user.getMobile());
        row.setEmail(user.getEmail());
        row.setStatus(user.getStatus());
        row.setSuperAdmin(user.isSuperAdmin() ? 1 : 0);
        row.setMustChangePassword(user.isMustChangePassword() ? 1 : 0);
        row.setCreatedTime(user.getCreatedTime());
        row.setUpdatedTime(user.getUpdatedTime());
        return row;
    }
}
