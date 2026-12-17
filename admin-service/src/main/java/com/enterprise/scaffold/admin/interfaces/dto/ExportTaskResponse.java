package com.enterprise.scaffold.admin.interfaces.dto;

/**
 * 提交和查询进度共用的响应。不包含服务器上的文件路径，
 * 下载走 {@code GET /api/exports/{taskId}/download}。
 */
public class ExportTaskResponse {

    private final String taskId;
    private final String exportCode;
    private final String status;
    private final int progressPercent;
    private final String errorMessage;
    private final String createdTime;

    public ExportTaskResponse(String taskId, String exportCode, String status, int progressPercent,
                              String errorMessage, String createdTime) {
        this.taskId = taskId;
        this.exportCode = exportCode;
        this.status = status;
        this.progressPercent = progressPercent;
        this.errorMessage = errorMessage;
        this.createdTime = createdTime;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getExportCode() {
        return exportCode;
    }

    public String getStatus() {
        return status;
    }

    public int getProgressPercent() {
        return progressPercent;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public String getCreatedTime() {
        return createdTime;
    }
}
