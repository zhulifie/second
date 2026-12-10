package com.enterprise.scaffold.user;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class PasswordHashTest {
    @Test
    public void adminPasswordMatches() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        assertTrue(encoder.matches("Admin@123",
                "$2a$10$oCuHAMnRtxP1pvo/hf1n/uDOxLTZV62BdTFjVp/v8NKVgkHVp4qXW"));
        assertTrue(encoder.matches("User@123",
                "$2a$10$b.vVIIMLQ1STXJipdeLwuupT/ITElvOHRKDE/jx42wPESwP9Tym6u"));
    }
}
