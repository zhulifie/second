package com.enterprise.scaffold.admin.application.service;

import com.enterprise.scaffold.admin.application.event.ExportRequestedEvent;
import com.enterprise.scaffold.admin.application.export.ExportDefinitionRegistry;
import com.enterprise.scaffold.admin.domain.storage.FileStorage;
import com.enterprise.scaffold.admin.domain.task.ExportFileMissingException;
import com.enterprise.scaffold.admin.domain.task.ExportNotReadyException;
import com.enterprise.scaffold.admin.domain.task.ExportTask;
import com.enterprise.scaffold.admin.domain.task.ExportTaskNotFoundException;
import com.enterprise.scaffold.admin.domain.task.ExportTaskRepository;
import com.enterprise.scaffold.admin.domain.task.ExportTaskStatus;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.UserContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.RejectedExecutionException;

/**
 * 导出用例。提交时只把任务放进内存并发布事件，不调用线程池的 execute。
 * 进度查询和下载与具体导出类型无关。
 *
 * <p>任务归属：提交时从当前登录用户（{@link UserContext}，由鉴权过滤器写入）
 * 记录提交人；查询和下载只允许提交人本人，当前用户是超级管理员时可以访问
 * 他人的任务。不符合归属时按“任务不存在”抛 {@link ExportTaskNotFoundException}
 * （404 语义），不暴露任务是否存在；未登录由 {@link UserContext#require()}
 * 按现有机制抛 401。
 */
@Service
public class ExportApplicationService {

    private static final Logger log = LoggerFactory.getLogger(ExportApplicationService.class);

    private final ExportTaskRepository taskRepository;
    private final ExportDefinitionRegistry definitionRegistry;
    private final ApplicationEventPublisher eventPublisher;
    private final FileStorage fileStorage;

    public ExportApplicationService(ExportTaskRepository taskRepository,
                                    ExportDefinitionRegistry definitionRegistry,
                                    ApplicationEventPublisher eventPublisher,
                                    FileStorage fileStorage) {
        this.taskRepository = taskRepository;
        this.definitionRegistry = definitionRegistry;
        this.eventPublisher = eventPublisher;
        this.fileStorage = fileStorage;
    }

    public ExportTask submit(String exportCode, Object query) {
        if (exportCode == null || exportCode.trim().isEmpty()) {
            throw new IllegalArgumentException("导出类型不能为空");
        }
        // 三种场景的编码都在这里登记；未注册的编码抛出「未注册的导出类型」。
        Class<?> queryType = definitionRegistry.queryTypeOf(exportCode);
        if (query != null && queryType != null && !queryType.isInstance(query)) {
            throw new IllegalArgumentException("查询参数类型不匹配，期望 " + queryType.getName());
        }
        LoginUser currentUser = UserContext.require();
        if (currentUser.getUserId() == null) {
            // 没有用户 id 就无法记录归属，之后本人也查不到自己的任务，按未登录处理。
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        ExportTask task = ExportTask.queued(exportCode, currentUser.getUserId(), currentUser.isSuperAdmin());
        taskRepository.save(task);
        try {
            eventPublisher.publishEvent(new ExportRequestedEvent(this, task.snapshot().getTaskId(), exportCode, query));
        } catch (RuntimeException ex) {
            // 失败信息会回传前端，只给通用文案；异常原文只进下面的日志。
            String message = isRejected(ex) ? "导出线程池已满，请稍后重试"
                    : ExportTask.GENERIC_FAILURE_MESSAGE;
            task.fail(message);
            log.error("导出事件未能交给异步监听器, taskId={}", task.snapshot().getTaskId(), ex);
            if (!isRejected(ex)) {
                throw ex;
            }
        }
        log.info("已提交导出任务, taskId={}, exportCode={}, status={}",
                task.snapshot().getTaskId(), exportCode, task.snapshot().getStatus());
        return task;
    }

    public ExportTask requireTask(String taskId) {
        LoginUser currentUser = UserContext.require();
        if (taskId == null || taskId.trim().isEmpty()) {
            throw new ExportTaskNotFoundException(taskId);
        }
        ExportTask task = taskRepository.findById(taskId.trim())
                .orElseThrow(() -> new ExportTaskNotFoundException(taskId));
        if (!task.canBeAccessedBy(currentUser.getUserId(), currentUser.isSuperAdmin())) {
            // 他人的任务按不存在处理，避免通过任务号探测任务是否存在。
            throw new ExportTaskNotFoundException(taskId);
        }
        return task;
    }

    public Path requireDownloadableFile(String taskId) {
        ExportTask.Snapshot snapshot = requireTask(taskId).snapshot();
        if (snapshot.getStatus() != ExportTaskStatus.SUCCESS) {
            throw new ExportNotReadyException(taskId, snapshot.getStatus());
        }
        Path path = fileStorage.resolve(snapshot.getFilePath());
        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            throw new ExportFileMissingException(taskId);
        }
        return path;
    }

    private static boolean isRejected(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof RejectedExecutionException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
