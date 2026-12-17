package com.enterprise.scaffold.common.http;

import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.crypto.SecretPolicy;
import com.enterprise.scaffold.common.security.ServiceAuthConstants;
import com.enterprise.scaffold.common.trace.TraceContext;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

public class OkHttpSupport {
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient client;
    private final ObjectMapper objectMapper;
    private final String serviceToken;

    public OkHttpSupport(ObjectMapper objectMapper, String serviceToken, long connectTimeoutMs, long readTimeoutMs) {
        this.objectMapper = objectMapper;
        // 服务间令牌 fail-fast：为空/过短/已知开发默认值时拒绝构造（即拒绝启动）。
        this.serviceToken = SecretPolicy.requireServiceToken(serviceToken);
        this.client = new OkHttpClient.Builder()
                .connectTimeout(connectTimeoutMs, TimeUnit.MILLISECONDS)
                .readTimeout(readTimeoutMs, TimeUnit.MILLISECONDS)
                .writeTimeout(readTimeoutMs, TimeUnit.MILLISECONDS)
                .build();
    }

    public <T> T get(String url, String userBearerToken, TypeReference<T> type) {
        Request.Builder builder = new Request.Builder().url(url).get();
        applyHeaders(builder, userBearerToken);
        return execute(builder.build(), type);
    }

    public <T> T post(String url, Object body, String userBearerToken, TypeReference<T> type) {
        try {
            String json = body == null ? "{}" : objectMapper.writeValueAsString(body);
            Request.Builder builder = new Request.Builder()
                    .url(url)
                    .post(RequestBody.create(json, JSON));
            applyHeaders(builder, userBearerToken);
            return execute(builder.build(), type);
        } catch (IOException ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "序列化请求失败");
        }
    }

    private void applyHeaders(Request.Builder builder, String userBearerToken) {
        builder.header(TraceContext.TRACE_HEADER, TraceContext.currentTraceId());
        builder.header(ServiceAuthConstants.SERVICE_TOKEN_HEADER, serviceToken);
        if (userBearerToken != null && !userBearerToken.isEmpty()) {
            if (userBearerToken.startsWith(ServiceAuthConstants.BEARER_PREFIX)) {
                builder.header(ServiceAuthConstants.USER_TOKEN_HEADER, userBearerToken);
            } else {
                builder.header(ServiceAuthConstants.USER_TOKEN_HEADER, ServiceAuthConstants.BEARER_PREFIX + userBearerToken);
            }
        }
        // 不再发送 X-Skip-Crypto：内部调用应走 /internal/ 路径（加密过滤器固定排除）
        // 并靠 X-Service-Token 鉴权，不能靠可伪造的跳过加密头。
    }

    private <T> T execute(Request request, TypeReference<T> type) {
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new BizException(ErrorCode.INTERNAL_ERROR, "远程调用失败: HTTP " + response.code());
            }
            String body = response.body().string();
            return objectMapper.readValue(body, type);
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "远程调用异常: " + ex.getMessage());
        }
    }
}
