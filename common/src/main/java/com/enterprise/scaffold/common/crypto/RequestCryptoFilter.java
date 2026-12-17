package com.enterprise.scaffold.common.crypto;

import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.util.StreamUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import javax.servlet.FilterChain;
import javax.servlet.ReadListener;
import javax.servlet.ServletException;
import javax.servlet.ServletInputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 出入参加密过滤器：
 * 请求头 X-AES-Key = RSA(AES密钥)，X-Timestamp、X-Nonce 防重放；
 * 请求体/响应体为 AES-GCM Base64 密文（仅对 JSON）。
 *
 * <p>路径语义：enabled=true 时，命中 include-path-prefixes 且未命中 exclude-paths 的请求
 * 必须走加密；/internal/（服务间调用，靠 X-Service-Token 鉴权）与 /api/crypto/public-key
 * （前端取公钥的入口）固定排除，不受配置影响。除此之外没有任何请求头可以跳过加密——
 * 旧的 X-Skip-Crypto 头已删除信任逻辑，带该头的请求与普通请求同等对待。</p>
 */
public class RequestCryptoFilter extends OncePerRequestFilter {
    public static final String HEADER_AES_KEY = "X-AES-Key";
    public static final String HEADER_TIMESTAMP = "X-Timestamp";
    public static final String HEADER_NONCE = "X-Nonce";

    private final CryptoProperties properties;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final PrivateKey privateKey;

    public RequestCryptoFilter(CryptoProperties properties, StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.properties = properties;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        if (properties.isEnabled()) {
            // fail-fast：开启加密却没有 RSA 私钥时拒绝启动，不能静默降级为明文。
            if (properties.getRsaPrivateKeyPem() == null || properties.getRsaPrivateKeyPem().trim().isEmpty()) {
                throw new IllegalStateException(
                        "scaffold.crypto.enabled=true 但未配置 RSA 私钥（scaffold.crypto.rsa-private-key-pem / RSA_PRIVATE_KEY），拒绝启动");
            }
            this.privateKey = RsaUtils.loadPrivateKey(properties.getRsaPrivateKeyPem().replace("\\n", "\n"));
        } else {
            this.privateKey = null;
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!properties.isEnabled()) {
            return true;
        }
        String path = request.getRequestURI();
        // 固定排除：内部服务调用（service-token 鉴权）与公钥下发入口。
        if (path.startsWith("/internal/") || "/api/crypto/public-key".equals(path)) {
            return true;
        }
        for (String exclude : split(properties.getExcludePaths())) {
            if (matchesPath(path, exclude)) {
                return true;
            }
        }
        for (String prefix : split(properties.getIncludePathPrefixes())) {
            if (matchesPath(path, prefix)) {
                return false;
            }
        }
        return true;
    }

    /** 路径前缀匹配按段边界："/actuator" 命中 "/actuator" 与 "/actuator/health"，不命中 "/actuatorX"。 */
    private static boolean matchesPath(String path, String prefix) {
        if (prefix.endsWith("/")) {
            return path.startsWith(prefix);
        }
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String timestamp = request.getHeader(HEADER_TIMESTAMP);
        String nonce = request.getHeader(HEADER_NONCE);
        String aesKeyHeader = request.getHeader(HEADER_AES_KEY);
        if (timestamp == null || nonce == null || aesKeyHeader == null) {
            writeError(response, ErrorCode.DECRYPT_FAILED, "缺少加解密请求头");
            return;
        }
        long ts;
        try {
            ts = Long.parseLong(timestamp);
        } catch (NumberFormatException ex) {
            writeError(response, ErrorCode.REPLAY_REJECTED, "时间戳无效");
            return;
        }
        long now = System.currentTimeMillis() / 1000L;
        if (Math.abs(now - ts) > properties.getReplayWindowSeconds()) {
            writeError(response, ErrorCode.REPLAY_REJECTED, "请求已过期");
            return;
        }
        String nonceKey = "scaffold:nonce:" + nonce;
        Boolean ok = redisTemplate.opsForValue().setIfAbsent(nonceKey, "1", properties.getReplayWindowSeconds(), TimeUnit.SECONDS);
        if (ok == null || !ok) {
            writeError(response, ErrorCode.REPLAY_REJECTED, "重复请求");
            return;
        }

        final byte[] aesKey;
        try {
            aesKey = RsaUtils.decryptBase64(privateKey, aesKeyHeader);
        } catch (RuntimeException ex) {
            writeError(response, ErrorCode.DECRYPT_FAILED, "AES 密钥解密失败");
            return;
        }

        byte[] body = StreamUtils.copyToByteArray(request.getInputStream());
        byte[] plainBody = body;
        if (body.length > 0) {
            try {
                String cipherText = new String(body, StandardCharsets.UTF_8).trim();
                // 允许 {"payload":"..."} 或纯密文字符串
                if (cipherText.startsWith("{")) {
                    @SuppressWarnings("unchecked")
                    java.util.Map<String, Object> map = objectMapper.readValue(cipherText, java.util.Map.class);
                    Object payload = map.get("payload");
                    if (payload == null) {
                        writeError(response, ErrorCode.DECRYPT_FAILED, "缺少 payload");
                        return;
                    }
                    cipherText = String.valueOf(payload);
                }
                String plain = AesUtils.decryptFromBase64(aesKey, cipherText);
                plainBody = plain.getBytes(StandardCharsets.UTF_8);
            } catch (RuntimeException ex) {
                writeError(response, ErrorCode.DECRYPT_FAILED, "请求体解密失败");
                return;
            }
        }

        HttpServletRequest wrappedRequest = new CachedBodyRequest(request, plainBody);
        ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);
        filterChain.doFilter(wrappedRequest, wrappedResponse);

        byte[] responseBody = wrappedResponse.getContentAsByteArray();
        if (responseBody.length > 0 && isJson(wrappedResponse.getContentType())) {
            String plain = new String(responseBody, StandardCharsets.UTF_8);
            String cipher = AesUtils.encryptToBase64(aesKey, plain);
            String out = objectMapper.writeValueAsString(java.util.Collections.singletonMap("payload", cipher));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            byte[] outBytes = out.getBytes(StandardCharsets.UTF_8);
            response.setContentLength(outBytes.length);
            response.getOutputStream().write(outBytes);
        } else {
            wrappedResponse.copyBodyToResponse();
        }
    }

    private void writeError(HttpServletResponse response, ErrorCode code, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), ApiResponse.fail(code, message));
    }

    private static boolean isJson(String contentType) {
        return contentType != null && contentType.contains("application/json");
    }

    private static Set<String> split(String raw) {
        Set<String> set = new HashSet<String>();
        if (raw == null || raw.trim().isEmpty()) {
            return set;
        }
        for (String part : raw.split(",")) {
            if (!part.trim().isEmpty()) {
                set.add(part.trim());
            }
        }
        return set;
    }

    private static final class CachedBodyRequest extends HttpServletRequestWrapper {
        private final byte[] body;

        private CachedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            final ByteArrayInputStream inputStream = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() { return inputStream.available() == 0; }
                @Override
                public boolean isReady() { return true; }
                @Override
                public void setReadListener(ReadListener readListener) { }
                @Override
                public int read() { return inputStream.read(); }
            };
        }

        @Override
        public int getContentLength() { return body.length; }

        @Override
        public long getContentLengthLong() { return body.length; }
    }
}
