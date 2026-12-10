package com.enterprise.scaffold.user.infrastructure.security;

import com.enterprise.scaffold.common.security.LoginUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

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
        redisTemplate.delete(key(jti));
    }

    private static String key(String jti) {
        return "scaffold:token:" + jti;
    }
}
