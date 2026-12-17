package com.enterprise.scaffold.common.crypto;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.servlet.FilterChain;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** X-Skip-Crypto 不再放行；加密开启但缺 RSA 私钥时构造即失败（启动 fail-fast）。 */
public class RequestCryptoFilterTest {

    private static String testOnlyPrivateKeyPem() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        return "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----";
    }

    private CryptoProperties enabledProperties() throws Exception {
        CryptoProperties properties = new CryptoProperties();
        properties.setEnabled(true);
        properties.setRsaPrivateKeyPem(testOnlyPrivateKeyPem());
        properties.setIncludePathPrefixes("/api/");
        properties.setExcludePaths("/actuator,/v3/api-docs,/swagger-ui,/api/crypto/public-key,/internal/");
        return properties;
    }

    @Test
    public void enabledWithoutPrivateKeyFailsFast() {
        CryptoProperties properties = new CryptoProperties();
        properties.setEnabled(true);
        properties.setRsaPrivateKeyPem("");
        assertThrows(IllegalStateException.class, () -> new RequestCryptoFilter(
                properties, Mockito.mock(StringRedisTemplate.class), new ObjectMapper()));
    }

    @Test
    public void skipCryptoHeaderNoLongerBypasses() throws Exception {
        RequestCryptoFilter filter = new RequestCryptoFilter(enabledProperties(),
                Mockito.mock(StringRedisTemplate.class), new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/users");
        request.setRequestURI("/api/users");
        request.addHeader("X-Skip-Crypto", "true");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (req, res) -> chained.set(true);

        filter.doFilter(request, response, chain);

        assertFalse(chained.get(), "带 X-Skip-Crypto 的明文请求不应被放行");
        assertTrue(response.getContentAsString().contains("40002"),
                "应返回解密失败错误码，实际: " + response.getContentAsString());
    }

    @Test
    public void internalPathStillExcludedForServiceCalls() throws Exception {
        RequestCryptoFilter filter = new RequestCryptoFilter(enabledProperties(),
                Mockito.mock(StringRedisTemplate.class), new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/auth/approval-handler/1");
        request.setRequestURI("/internal/auth/approval-handler/1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> chained.set(true));

        assertTrue(chained.get(), "/internal/ 服务间调用应排除加密（靠 service-token 鉴权）");
    }
}
