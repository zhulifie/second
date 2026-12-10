package com.enterprise.scaffold.admin.interfaces.advice;

import com.enterprise.scaffold.admin.domain.task.ExportFileMissingException;
import com.enterprise.scaffold.admin.domain.task.ExportNotReadyException;
import com.enterprise.scaffold.admin.domain.task.ExportTaskNotFoundException;
import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.api.ErrorCode;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ExportExceptionAdvice {
    @ExceptionHandler(ExportTaskNotFoundException.class)
    public ApiResponse<Void> notFound(ExportTaskNotFoundException ex) {
        return ApiResponse.fail(ErrorCode.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(ExportNotReadyException.class)
    public ApiResponse<Void> notReady(ExportNotReadyException ex) {
        return ApiResponse.fail(ErrorCode.EXPORT_NOT_READY, ex.getMessage());
    }

    @ExceptionHandler(ExportFileMissingException.class)
    public ApiResponse<Void> missing(ExportFileMissingException ex) {
        return ApiResponse.fail(ErrorCode.EXPORT_FILE_MISSING, ex.getMessage());
    }
}
