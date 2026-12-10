package com.enterprise.scaffold.common.crypto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class AesUtilsTest {
    @Test
    public void roundTrip() {
        byte[] key = AesUtils.randomKey(16);
        String cipher = AesUtils.encryptToBase64(key, "hello-手机号13800138000");
        assertEquals("hello-手机号13800138000", AesUtils.decryptFromBase64(key, cipher));
    }
}
