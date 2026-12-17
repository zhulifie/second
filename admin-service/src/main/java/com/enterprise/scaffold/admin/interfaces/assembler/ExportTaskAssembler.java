package com.enterprise.scaffold.admin.interfaces.assembler;

import com.enterprise.scaffold.admin.domain.task.ExportTask;
import com.enterprise.scaffold.admin.interfaces.dto.ExportTaskResponse;

import java.time.format.DateTimeFormatter;

public final class ExportTaskAssembler {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ExportTaskAssembler() {
    }

    public static ExportTaskResponse toResponse(ExportTask task) {
        ExportTask.Snapshot snapshot = task.snapshot();
        String createdTime = snapshot.getCreatedTime() == null ? "" : snapshot.getCreatedTime().format(FORMATTER);
        return new ExportTaskResponse(
                snapshot.getTaskId(),
                snapshot.getExportCode(),
                snapshot.getStatus().name(),
                snapshot.getProgressPercent(),
                // errorMessage 只存通用文案（见 ExportTask.fail），不含异常原文，可以回传。
                snapshot.getErrorMessage(),
                createdTime);
    }
}
