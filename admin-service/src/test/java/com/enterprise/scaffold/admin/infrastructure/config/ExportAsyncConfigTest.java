package com.enterprise.scaffold.admin.infrastructure.config;

import com.enterprise.scaffold.admin.application.event.ExportRequestedEvent;
import com.enterprise.scaffold.admin.application.listener.ExportRequestedListener;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.slf4j.spi.MDCAdapter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringJUnitConfig(classes = {
        ExportAsyncConfig.class,
        ExportAsyncConfigurer.class,
        ExportAsyncConfigTest.AsyncProbe.class
})
@TestPropertySource(properties = {
        "export.executor.core-pool-size=1",
        "export.executor.max-pool-size=2",
        "export.executor.queue-capacity=8",
        "export.executor.thread-name-prefix=excel-export-"
})
public class ExportAsyncConfigTest {

    @Autowired
    private AsyncProbe asyncProbe;

    @Autowired
    private ThreadPoolTaskExecutor exportTaskExecutor;

    @Test
    public void asyncRunsOnTheConfiguredPool() throws Exception {
        assertEquals(1, exportTaskExecutor.getCorePoolSize());
        assertEquals(2, exportTaskExecutor.getMaxPoolSize());
        assertEquals(8, exportTaskExecutor.getQueueCapacity());
        assertEquals("excel-export-", exportTaskExecutor.getThreadNamePrefix());

        AtomicReference<String> threadName = new AtomicReference<String>();
        CountDownLatch latch = new CountDownLatch(1);
        asyncProbe.capture(threadName, latch);

        assertTrue(latch.await(5, TimeUnit.SECONDS), "异步方法没有执行");
        assertNotNull(threadName.get());
        assertTrue(threadName.get().startsWith("excel-export-"), threadName.get());
    }

    @Test
    public void listenerMethodIsAsyncOnTheSameExecutorBean() throws Exception {
        Method method = ExportRequestedListener.class.getMethod("onExportRequested", ExportRequestedEvent.class);
        Async async = method.getAnnotation(Async.class);
        assertNotNull(async);
        assertEquals(ExportAsyncConfig.EXECUTOR_BEAN_NAME, async.value());
        assertNotNull(method.getAnnotation(EventListener.class));
    }


    @Test
    public void mdcOfSubmittingThreadIsCopiedToAsyncTaskAndClearedAfterwards() throws Exception {
        MDC.clear();
        MDC.put("traceId", "submit-trace-001");
        MDC.put("serviceName", "admin-service");

        AtomicReference<String> traceInTask = new AtomicReference<String>();
        AtomicReference<String> serviceInTask = new AtomicReference<String>();
        AtomicReference<String> threadName = new AtomicReference<String>();
        CountDownLatch latch = new CountDownLatch(1);
        asyncProbe.captureMdc(traceInTask, serviceInTask, threadName, latch);

        assertTrue(latch.await(5, TimeUnit.SECONDS), "异步方法没有执行");
        assertTrue(threadName.get().startsWith("excel-export-"), threadName.get());
        assertEquals("submit-trace-001", traceInTask.get());
        assertEquals("admin-service", serviceInTask.get());

        // 提交线程自己的 MDC 不受影响
        assertEquals("submit-trace-001", MDC.get("traceId"));
        MDC.clear();

        // 等装饰器的 finally 执行完，再在同一个工作线程上（绕过装饰器）读取它此刻的 MDC
        waitUntilIdle();
        Map<String, String> workerMdc = readWorkerThreadMdc(threadName.get());
        assertTrue(workerMdc == null || workerMdc.isEmpty(), "工作线程任务结束后 MDC 应被清掉: " + workerMdc);
    }

    @Test
    public void pooledThreadDoesNotLeakTraceIdIntoNextTaskSubmittedWithoutMdc() throws Exception {
        MDC.clear();
        MDC.put("traceId", "first-trace");
        MDC.put("serviceName", "admin-service");
        AtomicReference<String> first = new AtomicReference<String>();
        exportTaskExecutor.submit(new Runnable() {
            @Override
            public void run() {
                first.set(MDC.get("traceId"));
            }
        }).get(5, TimeUnit.SECONDS);
        assertEquals("first-trace", first.get());

        // 下一次提交没有 MDC：工作线程里也不能出现上一次的追踪号
        MDC.clear();
        AtomicReference<String> second = new AtomicReference<String>("unset");
        AtomicReference<String> secondService = new AtomicReference<String>("unset");
        exportTaskExecutor.submit(new Runnable() {
            @Override
            public void run() {
                second.set(MDC.get("traceId"));
                secondService.set(MDC.get("serviceName"));
            }
        }).get(5, TimeUnit.SECONDS);
        assertNull(second.get());
        assertNull(secondService.get());
    }

    private void waitUntilIdle() throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000;
        while (exportTaskExecutor.getActiveCount() > 0 && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        Thread.sleep(50);
        assertEquals(0, exportTaskExecutor.getActiveCount(), "工作线程仍在执行任务");
    }

    /**
     * 直接读取指定工作线程的 ThreadLocal 里保存的 MDC。
     * 不能通过再提交一个任务来读，因为提交的任务都会经过 MdcTaskDecorator，读到的会是提交线程的 MDC。
     * 依赖 Logback 的 LogbackMDCAdapter（Spring Boot 默认日志实现）。
     */
    @SuppressWarnings("unchecked")
    private static Map<String, String> readWorkerThreadMdc(String workerName) throws Exception {
        Thread worker = null;
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            if (workerName.equals(t.getName())) {
                worker = t;
            }
        }
        assertNotNull(worker, "找不到工作线程 " + workerName);
        MDCAdapter adapter = MDC.getMDCAdapter();
        Field copyOnThreadLocal = adapter.getClass().getDeclaredField("copyOnThreadLocal");
        copyOnThreadLocal.setAccessible(true);
        ThreadLocal<?> threadLocal = (ThreadLocal<?>) copyOnThreadLocal.get(adapter);

        Field threadLocals = Thread.class.getDeclaredField("threadLocals");
        threadLocals.setAccessible(true);
        Object map = threadLocals.get(worker);
        if (map == null) {
            return Collections.emptyMap();
        }
        Method getEntry = map.getClass().getDeclaredMethod("getEntry", ThreadLocal.class);
        getEntry.setAccessible(true);
        Object entry = getEntry.invoke(map, threadLocal);
        if (entry == null) {
            return Collections.emptyMap();
        }
        Field value = entry.getClass().getDeclaredField("value");
        value.setAccessible(true);
        return (Map<String, String>) value.get(entry);
    }

    @Component
    static class AsyncProbe {
        @Async(ExportAsyncConfig.EXECUTOR_BEAN_NAME)
        public void capture(AtomicReference<String> threadName, CountDownLatch latch) {
            threadName.set(Thread.currentThread().getName());
            latch.countDown();
        }

        @Async(ExportAsyncConfig.EXECUTOR_BEAN_NAME)
        public void captureMdc(AtomicReference<String> traceId, AtomicReference<String> serviceName,
                               AtomicReference<String> threadName, CountDownLatch latch) {
            traceId.set(MDC.get("traceId"));
            serviceName.set(MDC.get("serviceName"));
            threadName.set(Thread.currentThread().getName());
            latch.countDown();
        }
    }
}
