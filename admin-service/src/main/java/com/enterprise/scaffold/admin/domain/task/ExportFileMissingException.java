package com.enterprise.scaffold.admin.domain.task;

public class ExportFileMissingException extends RuntimeException {

    public ExportFileMissingException(String taskId) {
        super("导出文件不存在或已被删除: " + taskId);
    }
}
