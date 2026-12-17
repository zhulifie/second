package com.enterprise.scaffold.common.crypto;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 密钥 fail-fast 校验。文中出现的旧开发默认值仅用于验证黑名单拦截；
 * 其余密钥均为 test-only 占位值，不是真实密钥。
 */
public class SecretPolicyTest {

    @Test
    public void jwtSecretRejectsEmptyShortAndKnownDevDefault() {
        assertThrows(IllegalStateException.class, () -> SecretPolicy.requireJwtSecret(null));
        assertThrows(IllegalStateException.class, () -> SecretPolicy.requireJwtSecret(""));
        assertThrows(IllegalStateException.class, () -> SecretPolicy.requireJwtSecret("short-test-only"));
        // 已知开发默认值（37 字节，长度够但必须被黑名单拦截）
        assertThrows(IllegalStateException.class,
                () -> SecretPolicy.requireJwtSecret("dev-only-change-me-please-32bytes-min"));
    }

    @Test
    public void jwtSecretAcceptsLongRandomLookingTestOnlyValue() {
        byte[] bytes = SecretPolicy.requireJwtSecret("test-only-jwt-secret-0123456789abcdef");
        assertEquals(37, bytes.length);
    }

    @Test
    public void serviceTokenRejectsEmptyShortAndKnownDevDefault() {
        assertThrows(IllegalStateException.class, () -> SecretPolicy.requireServiceToken(null));
        assertThrows(IllegalStateException.class, () -> SecretPolicy.requireServiceToken("  "));
        assertThrows(IllegalStateException.class, () -> SecretPolicy.requireServiceToken("short"));
        assertThrows(IllegalStateException.class,
                () -> SecretPolicy.requireServiceToken("dev-service-token-change-me"));
        assertEquals("test-only-service-token-0123456789",
                SecretPolicy.requireServiceToken("test-only-service-token-0123456789"));
    }

    @Test
    public void dbAesKeyRejectsEmptyDevDefaultAndBadLength() {
        assertThrows(IllegalStateException.class, () -> SecretPolicy.requireDbAesKeyBase64(null));
        assertThrows(IllegalStateException.class, () -> SecretPolicy.requireDbAesKeyBase64(""));
        assertThrows(IllegalStateException.class,
                () -> SecretPolicy.requireDbAesKeyBase64("r6N4J1Nb9TW5mFxhA6fUUg=="));
        assertThrows(IllegalStateException.class, () -> SecretPolicy.requireDbAesKeyBase64("not-base64!!"));
        String tenBytes = Base64.getEncoder().encodeToString(new byte[10]);
        assertThrows(IllegalStateException.class, () -> SecretPolicy.requireDbAesKeyBase64(tenBytes));
    }

    @Test
    public void dbAesKeyAccepts16ByteTestOnlyKey() {
        byte[] key = new byte[16];
        for (int i = 0; i < key.length; i++) {
            key[i] = (byte) (i + 1);
        }
        String b64 = Base64.getEncoder().encodeToString(key);
        assertEquals(16, SecretPolicy.requireDbAesKeyBase64(b64).length);
    }
}
