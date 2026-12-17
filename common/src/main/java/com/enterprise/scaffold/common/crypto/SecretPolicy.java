package com.enterprise.scaffold.common.crypto;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

/**
 * 密钥强度与已知开发默认值校验（fail-fast）。
 *
 * <p>黑名单里出现旧开发默认值只是为了在启动时拦截它们，绝不能把这些值当作可用默认配置。
 * 校验失败只报配置项名称，不回显密钥内容。</p>
 */
public final class SecretPolicy {

    /** JWT HS256 密钥最小字节数。 */
    public static final int JWT_SECRET_MIN_BYTES = 32;
    /** 服务间调用令牌最小长度（字符）。 */
    public static final int SERVICE_TOKEN_MIN_LENGTH = 16;

    // 已知开发默认值黑名单：曾出现在 application.yml / scripts/start-local.sh / .env.example 中。
    private static final Set<String> KNOWN_DEV_JWT_SECRETS = new HashSet<String>(Arrays.asList(
            "dev-only-change-me-please-32bytes-min"
    ));
    private static final Set<String> KNOWN_DEV_SERVICE_TOKENS = new HashSet<String>(Arrays.asList(
            "dev-service-token-change-me"
    ));
    private static final Set<String> KNOWN_DEV_DB_AES_KEYS = new HashSet<String>(Arrays.asList(
            "r6N4J1Nb9TW5mFxhA6fUUg=="
    ));

    private SecretPolicy() {
    }

    /** 校验 JWT secret：不能为空、不能是已知开发默认值、UTF-8 字节数不能少于 32（不再零填充）。 */
    public static byte[] requireJwtSecret(String secret) {
        if (secret == null || secret.trim().isEmpty()) {
            throw new IllegalStateException("未配置 JWT secret（scaffold.jwt.secret / JWT_SECRET），拒绝启动");
        }
        String value = secret.trim();
        if (KNOWN_DEV_JWT_SECRETS.contains(value)) {
            throw new IllegalStateException("JWT secret 仍为已知开发默认值，请通过 JWT_SECRET 注入随机密钥，拒绝启动");
        }
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < JWT_SECRET_MIN_BYTES) {
            throw new IllegalStateException("JWT secret 过短：至少需要 " + JWT_SECRET_MIN_BYTES
                    + " 字节，当前 " + bytes.length + " 字节，拒绝启动");
        }
        return bytes;
    }

    /** 校验服务间调用令牌：不能为空、不能是已知开发默认值、长度不能过短。 */
    public static String requireServiceToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            throw new IllegalStateException("未配置 service-token（scaffold.service-token / SERVICE_TOKEN），拒绝启动");
        }
        String value = token.trim();
        if (KNOWN_DEV_SERVICE_TOKENS.contains(value)) {
            throw new IllegalStateException("service-token 仍为已知开发默认值，请通过 SERVICE_TOKEN 注入随机令牌，拒绝启动");
        }
        if (value.length() < SERVICE_TOKEN_MIN_LENGTH) {
            throw new IllegalStateException("service-token 过短：至少需要 " + SERVICE_TOKEN_MIN_LENGTH
                    + " 个字符，拒绝启动");
        }
        return value;
    }

    /**
     * 校验 DB 字段加密 AES 密钥（Base64）：不能为空、不能是已知开发默认值，
     * 解码后必须是合法 AES 密钥长度（16/24/32 字节）。返回解码后的密钥字节。
     */
    public static byte[] requireDbAesKeyBase64(String base64Key) {
        if (base64Key == null || base64Key.trim().isEmpty()) {
            throw new IllegalStateException("未配置 DB AES 密钥（DB_AES_KEY_BASE64 / scaffold.db.aes-key-base64），拒绝启动");
        }
        String value = base64Key.trim();
        if (KNOWN_DEV_DB_AES_KEYS.contains(value)) {
            throw new IllegalStateException("DB AES 密钥仍为已知开发默认值，请通过 DB_AES_KEY_BASE64 注入随机密钥，拒绝启动");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("DB AES 密钥不是合法的 Base64，拒绝启动", ex);
        }
        if (bytes.length != 16 && bytes.length != 24 && bytes.length != 32) {
            throw new IllegalStateException("DB AES 密钥长度不合法：解码后应为 16/24/32 字节，当前 "
                    + bytes.length + " 字节，拒绝启动");
        }
        return bytes;
    }
}
