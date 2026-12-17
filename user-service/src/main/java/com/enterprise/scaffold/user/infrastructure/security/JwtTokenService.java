package com.enterprise.scaffold.user.infrastructure.security;

import com.enterprise.scaffold.common.crypto.SecretPolicy;
import com.enterprise.scaffold.common.security.LoginUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtTokenService {
    private final JwtProperties properties;
    private final SecretKey key;

    public JwtTokenService(JwtProperties properties) {
        this.properties = properties;
        // fail-fast：secret 为空、不足 32 字节或为已知开发默认值时拒绝启动，不再零填充弱密钥。
        byte[] bytes = SecretPolicy.requireJwtSecret(properties.getSecret());
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public String createToken(LoginUser user) {
        Date now = new Date();
        Date exp = new Date(now.getTime() + properties.getExpireSeconds() * 1000L);
        return Jwts.builder()
                .setId(UUID.randomUUID().toString())
                .setSubject(String.valueOf(user.getUserId()))
                .claim("username", user.getUsername())
                .claim("superAdmin", user.isSuperAdmin())
                .claim("mustChangePassword", user.isMustChangePassword())
                .setIssuedAt(now)
                .setExpiration(exp)
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token).getBody();
    }

    public String tokenId(String token) {
        return parse(token).getId();
    }

    public long expireSeconds() {
        return properties.getExpireSeconds();
    }
}
