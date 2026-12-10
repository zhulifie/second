package com.enterprise.scaffold.common.trace;

import org.slf4j.MDC;

import java.util.UUID;

public final class TraceContext {
    public static final String TRACE_HEADER = "X-Trace-Id";
    public static final String MDC_TRACE_ID = "traceId";
    public static final String MDC_SERVICE = "serviceName";

    private TraceContext() {
    }

    public static String ensureTraceId(String incoming) {
        String traceId = incoming == null || incoming.trim().isEmpty() ? newTraceId() : incoming.trim();
        MDC.put(MDC_TRACE_ID, traceId);
        return traceId;
    }

    public static void setServiceName(String serviceName) {
        if (serviceName != null) {
            MDC.put(MDC_SERVICE, serviceName);
        }
    }

    public static String currentTraceId() {
        String id = MDC.get(MDC_TRACE_ID);
        return id == null ? "" : id;
    }

    public static void clear() {
        MDC.remove(MDC_TRACE_ID);
        MDC.remove(MDC_SERVICE);
    }

    public static String newTraceId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
