package com.enterprise.scaffold.user.infrastructure.security;

import com.enterprise.scaffold.common.security.LoginUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 登录态存储：Redis 中以 jti 为键保存 LoginUser 快照（含 mustChangePassword），
 * 并维护 userId -> jti 集合索引，以便改密时吊销该用户的其他会话。
 */
@Component
public class TokenStore {
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public TokenStore(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public void save(String jti, LoginUser user, long expireSeconds) {
        try {
            redisTemplate.opsForValue().set(key(jti), objectMapper.writeValueAsString(user), expireSeconds, TimeUnit.SECONDS);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("序列化登录态失败", ex);
        }
        if (user.getUserId() != null) {
            String indexKey = userIndexKey(user.getUserId());
            redisTemplate.opsForSet().add(indexKey, jti);
            redisTemplate.expire(indexKey, expireSeconds, TimeUnit.SECONDS);
        }
    }

    public LoginUser get(String jti) {
        String json = redisTemplate.opsForValue().get(key(jti));
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(json, LoginUser.class);
        } catch (Exception ex) {
            return null;
        }
    }

    public void remove(String jti) {
        LoginUser user = get(jti);
        redisTemplate.delete(key(jti));
        if (user != null && user.getUserId() != null) {
            redisTemplate.opsForSet().remove(userIndexKey(user.getUserId()), jti);
        }
    }

    /** 用最新快照覆盖当前会话（如改密后清除 mustChangePassword），尽量保留原剩余 TTL。 */
    public void refresh(String jti, LoginUser user, long fallbackExpireSeconds) {
        Long ttl = redisTemplate.getExpire(key(jti), TimeUnit.SECONDS);
        long expire = (ttl != null && ttl > 0) ? ttl : fallbackExpireSeconds;
        save(jti, user, expire);
    }

    /** 吊销某用户除 keepJti 外的全部会话（改密后调用）；keepJti 为 null 时吊销全部。 */
    public void revokeOtherSessions(Long userId, String keepJti) {
        if (userId == null) {
            return;
        }
        String indexKey = userIndexKey(userId);
        Set<String> jtis = redisTemplate.opsForSet().members(indexKey);
        if (jtis == null) {
            return;
        }
        for (String jti : jtis) {
            if (keepJti != null && keepJti.equals(jti)) {
                continue;
            }
            redisTemplate.delete(key(jti));
            redisTemplate.opsForSet().remove(indexKey, jti);
        }
    }

    private static String key(String jti) {
        return "scaffold:token:" + jti;
    }

    private static String userIndexKey(Long userId) {
        return "scaffold:token:user:" + userId;
    }
}
