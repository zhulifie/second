package com.enterprise.scaffold.admin.infrastructure.config;

import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

import java.util.Map;

/**
 * 把提交任务的线程上的 MDC（traceId、serviceName 等）带到线程池的工作线程。
 *
 * <p>{@link #decorate(Runnable)} 在提交任务的线程上执行，此时拷贝一份 MDC；
 * 返回的 Runnable 在工作线程上执行，开始时设置这份拷贝，结束时在 finally 里恢复工作线程原来的 MDC，
 * 避免线程池复用线程时把上一个任务的追踪号带到下一个任务。
 * 提交时 MDC 为空，工作线程执行期间 MDC 也为空，不会伪造追踪号。
 */
public class MdcTaskDecorator implements TaskDecorator {

    @Override
    public Runnable decorate(final Runnable runnable) {
        final Map<String, String> submittedContext = MDC.getCopyOfContextMap();
        return new Runnable() {
            @Override
            public void run() {
                Map<String, String> previousContext = MDC.getCopyOfContextMap();
                setContext(submittedContext);
                try {
                    runnable.run();
                } finally {
                    setContext(previousContext);
                }
            }
        };
    }

    private static void setContext(Map<String, String> context) {
        if (context == null || context.isEmpty()) {
            MDC.clear();
        } else {
            MDC.setContextMap(context);
        }
    }
}
