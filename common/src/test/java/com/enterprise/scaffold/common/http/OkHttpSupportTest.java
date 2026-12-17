package com.enterprise.scaffold.common.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.Request;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** OkHttpSupport 不再发送 X-Skip-Crypto，且弱 service-token 构造即失败。密钥均为 test-only。 */
public class OkHttpSupportTest {

    @Test
    public void weakServiceTokenFailsFast() {
        assertThrows(IllegalStateException.class,
                () -> new OkHttpSupport(new ObjectMapper(), "", 1000, 1000));
        assertThrows(IllegalStateException.class,
                () -> new OkHttpSupport(new ObjectMapper(), "dev-service-token-change-me", 1000, 1000));
    }

    @Test
    public void doesNotSendSkipCryptoHeader() throws Exception {
        OkHttpSupport http = new OkHttpSupport(new ObjectMapper(),
                "test-only-service-token-0123456789", 3000, 3000);
        Request.Builder builder = new Request.Builder()
                .url("http://127.0.0.1/internal/auth/approval-handler/1").get();
        Method applyHeaders = OkHttpSupport.class.getDeclaredMethod(
                "applyHeaders", Request.Builder.class, String.class);
        applyHeaders.setAccessible(true);
        applyHeaders.invoke(http, builder, null);
        Request request = builder.build();
        assertNull(request.header("X-Skip-Crypto"), "不应再发送 X-Skip-Crypto 头");
        assertEquals("test-only-service-token-0123456789", request.header("X-Service-Token"));
    }
}
