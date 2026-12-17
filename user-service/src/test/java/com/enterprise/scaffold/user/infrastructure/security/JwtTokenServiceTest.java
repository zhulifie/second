package com.enterprise.scaffold.user.infrastructure.security;

import com.enterprise.scaffold.common.security.LoginUser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** JWT 弱密钥 fail-fast。密钥均为 test-only 占位值，旧开发默认值仅用于验证黑名单。 */
public class JwtTokenServiceTest {

    private JwtProperties properties(String secret) {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(secret);
        properties.setExpireSeconds(7200);
        return properties;
    }

    @Test
    public void rejectsEmptyShortAndKnownDevDefaultSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtTokenService(properties(null)));
        assertThrows(IllegalStateException.class, () -> new JwtTokenService(properties("")));
        assertThrows(IllegalStateException.class, () -> new JwtTokenService(properties("short-test-only")));
        assertThrows(IllegalStateException.class,
                () -> new JwtTokenService(properties("dev-only-change-me-please-32bytes-min")));
    }

    @Test
    public void acceptsStrongTestOnlySecretAndRoundTrips() {
        JwtTokenService service = new JwtTokenService(properties("test-only-jwt-secret-0123456789abcdef"));
        LoginUser user = new LoginUser();
        user.setUserId(42L);
        user.setUsername("someone");
        String token = service.createToken(user);
        assertEquals("42", service.parse(token).getSubject());
        assertEquals(service.tokenId(token), service.parse(token).getId());
    }
}
