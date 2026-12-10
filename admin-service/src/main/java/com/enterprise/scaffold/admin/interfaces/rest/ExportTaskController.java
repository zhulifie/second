package com.enterprise.scaffold.admin.interfaces.rest;

import com.enterprise.scaffold.admin.application.service.ExportApplicationService;
import com.enterprise.scaffold.admin.interfaces.assembler.ExportTaskAssembler;
import com.enterprise.scaffold.admin.interfaces.dto.ExportTaskResponse;
import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.security.RequirePermission;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.file.Path;

@RestController
@RequestMapping("/api/exports")
public class ExportTaskController {
    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ExportApplicationService exportApplicationService;

    public ExportTaskController(ExportApplicationService exportApplicationService) {
        this.exportApplicationService = exportApplicationService;
    }

    @GetMapping("/{taskId}")
    @RequirePermission("export:employee")
    public ApiResponse<ExportTaskResponse> progress(@PathVariable("taskId") String taskId) {
        return ApiResponse.ok(ExportTaskAssembler.toResponse(exportApplicationService.requireTask(taskId)));
    }

    @GetMapping("/{taskId}/download")
    @RequirePermission("export:employee")
    public ResponseEntity<Resource> download(@PathVariable("taskId") String taskId) {
        Path path = exportApplicationService.requireDownloadableFile(taskId);
        FileSystemResource resource = new FileSystemResource(path.toFile());
        long length;
        try {
            length = resource.contentLength();
        } catch (IOException ex) {
            throw new BizException(ErrorCode.EXPORT_FILE_MISSING);
        }
        String filename = path.getFileName() == null ? "export.xlsx" : path.getFileName().toString();
        return ResponseEntity.ok()
                .contentType(XLSX)
                .contentLength(length)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(filename))
                .body(resource);
    }

    private static String contentDisposition(String asciiName) {
        String encoded;
        try {
            encoded = URLEncoder.encode("公司员工.xlsx", "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException ex) {
            throw new IllegalStateException(ex);
        }
        return "attachment; filename=\"" + asciiName + "\"; filename*=UTF-8''" + encoded;
    }
}
