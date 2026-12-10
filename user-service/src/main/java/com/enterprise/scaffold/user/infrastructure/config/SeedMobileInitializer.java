package com.enterprise.scaffold.user.infrastructure.config;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.enterprise.scaffold.user.infrastructure.persistence.dataobject.SysUserDO;
import com.enterprise.scaffold.user.infrastructure.persistence.mapper.SysUserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 种子用户的手机号/邮箱在首次启动时通过 TypeHandler 加密写入。
 */
@Component
public class SeedMobileInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SeedMobileInitializer.class);
    private final SysUserMapper userMapper;

    public SeedMobileInitializer(SysUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public void run(ApplicationArguments args) {
        updateIfEmpty("admin", "13800000000", "admin@example.com");
        updateIfEmpty("zhangsan", "13900000001", "zhangsan@example.com");
    }

    private void updateIfEmpty(String username, String mobile, String email) {
        SysUserDO user = userMapper.selectOne(Wrappers.<SysUserDO>lambdaQuery().eq(SysUserDO::getUsername, username));
        if (user == null) {
            return;
        }
        if (user.getMobile() == null || user.getMobile().isEmpty()) {
            user.setMobile(mobile);
            user.setEmail(email);
            userMapper.updateById(user);
            log.info("已补齐用户敏感字段加密存储, username={}", username);
        }
    }
}
