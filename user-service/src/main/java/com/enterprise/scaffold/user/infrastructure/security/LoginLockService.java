package com.enterprise.scaffold.user.infrastructure.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class LoginLockService {
    private final StringRedisTemplate redisTemplate;
    private final int maxFail;
    private final long lockSeconds;

    public LoginLockService(StringRedisTemplate redisTemplate,
                            @Value("${scaffold.login.max-fail:5}") int maxFail,
                            @Value("${scaffold.login.lock-seconds:600}") long lockSeconds) {
        this.redisTemplate = redisTemplate;
        this.maxFail = maxFail;
        this.lockSeconds = lockSeconds;
    }

    public boolean isLocked(String username) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(lockKey(username)));
    }

    public void onFail(String username) {
        String failKey = failKey(username);
        Long count = redisTemplate.opsForValue().increment(failKey);
        if (count != null && count == 1L) {
            redisTemplate.expire(failKey, lockSeconds, TimeUnit.SECONDS);
        }
        if (count != null && count >= maxFail) {
            redisTemplate.opsForValue().set(lockKey(username), "1", lockSeconds, TimeUnit.SECONDS);
            redisTemplate.delete(failKey);
        }
    }

    public void onSuccess(String username) {
        redisTemplate.delete(failKey(username));
        redisTemplate.delete(lockKey(username));
    }

    private static String failKey(String username) {
        return "scaffold:login:fail:" + username;
    }

    private static String lockKey(String username) {
        return "scaffold:login:lock:" + username;
    }
}
