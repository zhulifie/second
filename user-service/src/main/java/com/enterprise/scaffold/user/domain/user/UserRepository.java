package com.enterprise.scaffold.user.domain.user;

import java.util.List;
import java.util.Optional;

public interface UserRepository {
    Optional<SysUser> findByUsername(String username);
    Optional<SysUser> findById(Long id);
    long count(String usernameLike);
    List<SysUser> page(String usernameLike, int pageNo, int pageSize);
    SysUser save(SysUser user);
    void update(SysUser user);
    /** 是否存在启用状态的超级管理员（首启引导判断用）。 */
    boolean existsEnabledSuperAdmin();
}
