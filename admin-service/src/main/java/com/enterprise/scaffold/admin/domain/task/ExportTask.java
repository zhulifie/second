package com.enterprise.scaffold.admin.domain.task;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 一次导出任务。字段写入与读取都加锁，避免查询接口看见“已成功但进度仍是旧值”。
 *
 * <p>任务记录提交人（{@code ownerId}，以及提交时提交人是否为超级管理员）。
 * 查询和下载只允许提交人本人，当前用户是超级管理员时可以访问他人的任务；
 * 校验在应用服务里做，不符合时按“任务不存在”处理，不暴露任务是否存在。
 *
 * <p>{@link #fail(String)} 存的错误信息会原样回传前端，所以只能传可以给用户看的
 * 通用文案，绝不能把异常原文（可能含文件路径、SQL 等内部细节）传进来；
 * 异常详情只写内部日志。
 */
public final class ExportTask {

    /** 通用失败文案：内部异常不向前端暴露细节时用它。 */
    public static final String GENERIC_FAILURE_MESSAGE = "导出失败，请稍后重试";

    /** 实际导出行数与总数不一致（少数据或多数据）时的失败文案。 */
    public static final String INCOMPLETE_FAILURE_MESSAGE = "导出数据不完整，请稍后重试";

    private final String taskId;
    private final String exportCode;
    private final Long ownerId;
    private final boolean ownerSuperAdmin;
    private final LocalDateTime createdTime;
    private ExportTaskStatus status;
    private int progressPercent;
    private String filePath;
    private String errorMessage;

    private ExportTask(String taskId, String exportCode, Long ownerId, boolean ownerSuperAdmin,
                       LocalDateTime createdTime) {
        this.taskId = taskId;
        this.exportCode = exportCode;
        this.ownerId = ownerId;
        this.ownerSuperAdmin = ownerSuperAdmin;
        this.createdTime = createdTime;
        this.status = ExportTaskStatus.QUEUED;
        this.progressPercent = 0;
    }

    public static ExportTask queued(String exportCode, Long ownerId, boolean ownerSuperAdmin) {
        return new ExportTask(UUID.randomUUID().toString(), exportCode, ownerId, ownerSuperAdmin,
                LocalDateTime.now());
    }

    /**
     * 当前用户能否查询/下载这个任务：提交人本人可以，超级管理员可以访问任何人的任务。
     * 没有提交人记录的任务（ownerId 为空）只有超级管理员能访问。
     */
    public boolean canBeAccessedBy(Long userId, boolean superAdmin) {
        if (superAdmin) {
            return true;
        }
        return ownerId != null && ownerId.equals(userId);
    }

    public synchronized void markRunning() {
        if (this.status != ExportTaskStatus.QUEUED) {
            throw new IllegalStateException("只有排队中的任务可以开始执行");
        }
        this.status = ExportTaskStatus.RUNNING;
    }

    public synchronized void updateProgress(int percent) {
        if (this.status != ExportTaskStatus.RUNNING) {
            return;
        }
        int safe = percent;
        if (safe < 0) {
            safe = 0;
        }
        if (safe > 100) {
            safe = 100;
        }
        if (safe < this.progressPercent) {
            return;
        }
        this.progressPercent = safe;
    }

    public synchronized void succeed(String storedFilePath) {
        this.filePath = storedFilePath;
        this.progressPercent = 100;
        this.errorMessage = null;
        this.status = ExportTaskStatus.SUCCESS;
    }

    /**
     * 标记失败。{@code message} 会回传前端，只能是通用文案，不能是异常原文。
     */
    public synchronized void fail(String message) {
        if (this.status == ExportTaskStatus.SUCCESS) {
            return;
        }
        this.errorMessage = normalize(message);
        this.status = ExportTaskStatus.FAILED;
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(taskId, exportCode, ownerId, ownerSuperAdmin, status, progressPercent,
                filePath, errorMessage, createdTime);
    }

    private static String normalize(String message) {
        String text = message == null ? "" : message.replace('\r', ' ').replace('\n', ' ').trim();
        if (text.isEmpty()) {
            text = GENERIC_FAILURE_MESSAGE;
        }
        if (text.length() > 500) {
            return text.substring(0, 500);
        }
        return text;
    }

    /**
     * 给接口层看的稳定快照。filePath 是服务器上的存储定位符，只供下载时定位文件，
     * 不能放进接口响应。
     */
    public static final class Snapshot {
        private final String taskId;
        private final String exportCode;
        private final Long ownerId;
        private final boolean ownerSuperAdmin;
        private final ExportTaskStatus status;
        private final int progressPercent;
        private final String filePath;
        private final String errorMessage;
        private final LocalDateTime createdTime;

        public Snapshot(String taskId, String exportCode, Long ownerId, boolean ownerSuperAdmin,
                        ExportTaskStatus status, int progressPercent,
                        String filePath, String errorMessage, LocalDateTime createdTime) {
            this.taskId = taskId;
            this.exportCode = exportCode;
            this.ownerId = ownerId;
            this.ownerSuperAdmin = ownerSuperAdmin;
            this.status = status;
            this.progressPercent = progressPercent;
            this.filePath = filePath;
            this.errorMessage = errorMessage;
            this.createdTime = createdTime;
        }

        public String getTaskId() {
            return taskId;
        }

        public String getExportCode() {
            return exportCode;
        }

        public Long getOwnerId() {
            return ownerId;
        }

        public boolean isOwnerSuperAdmin() {
            return ownerSuperAdmin;
        }

        public ExportTaskStatus getStatus() {
            return status;
        }

        public int getProgressPercent() {
            return progressPercent;
        }

        public String getFilePath() {
            return filePath;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public LocalDateTime getCreatedTime() {
            return createdTime;
        }
    }
}
