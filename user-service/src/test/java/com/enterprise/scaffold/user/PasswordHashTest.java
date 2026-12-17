package com.enterprise.scaffold.user;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BCrypt 往返校验。口令为 test-only 占位值；
 * 不再写死任何种子账号默认口令（种子账号已由 V3 迁移禁用，见迁移说明）。
 */
public class PasswordHashTest {
    @Test
    public void bcryptRoundTrip() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String hash = encoder.encode("TestOnly@12345");
        assertTrue(encoder.matches("TestOnly@12345", hash));
        assertFalse(encoder.matches("TestOnly@54321", hash));
    }
}
