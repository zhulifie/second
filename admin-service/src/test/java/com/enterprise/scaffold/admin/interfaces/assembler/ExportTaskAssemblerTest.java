package com.enterprise.scaffold.admin.interfaces.assembler;

import com.enterprise.scaffold.admin.domain.task.ExportTask;
import com.enterprise.scaffold.admin.interfaces.dto.ExportTaskResponse;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 响应脱敏：不带服务器文件路径，失败信息只给通用文案。
 */
public class ExportTaskAssemblerTest {

    @Test
    public void responseHasNoFilePathFieldOrValue() throws Exception {
        ExportTask task = ExportTask.queued("company-employee", 1L, false);
        task.markRunning();
        task.succeed("/data/secret/export/company-employee-abc.xlsx");

        ExportTaskResponse response = ExportTaskAssembler.toResponse(task);

        assertEquals("SUCCESS", response.getStatus());
        assertNull(response.getErrorMessage());
        for (Field field : ExportTaskResponse.class.getDeclaredFields()) {
            assertFalse("filePath".equals(field.getName()), "响应不应包含 filePath 字段");
            field.setAccessible(true);
            Object value = field.get(response);
            assertFalse(value != null && String.valueOf(value).contains("/data/secret"),
                    "响应字段 " + field.getName() + " 泄漏了文件路径: " + value);
        }
        for (Method method : ExportTaskResponse.class.getDeclaredMethods()) {
            assertFalse("getFilePath".equals(method.getName()), "响应不应包含 getFilePath()");
        }
    }

    @Test
    public void failedResponseOnlyCarriesGenericMessage() {
        ExportTask task = ExportTask.queued("company-employee", 1L, false);
        task.markRunning();
        task.fail(ExportTask.GENERIC_FAILURE_MESSAGE);

        ExportTaskResponse response = ExportTaskAssembler.toResponse(task);

        assertEquals("FAILED", response.getStatus());
        assertEquals(ExportTask.GENERIC_FAILURE_MESSAGE, response.getErrorMessage());
    }
}
