package com.enterprise.scaffold.admin.application.service;

import com.enterprise.scaffold.admin.application.event.ExportRequestedEvent;
import com.enterprise.scaffold.admin.application.export.ExportDefinitionRegistry;
import com.enterprise.scaffold.admin.application.export.ExportHandlerRegistry;
import com.enterprise.scaffold.admin.domain.employee.EmployeeExportQuery;
import com.enterprise.scaffold.admin.domain.export.PagedExportHandler;
import com.enterprise.scaffold.admin.domain.storage.FileStorage;
import com.enterprise.scaffold.admin.domain.task.ExportNotReadyException;
import com.enterprise.scaffold.admin.domain.task.ExportTask;
import com.enterprise.scaffold.admin.domain.task.ExportTaskNotFoundException;
import com.enterprise.scaffold.admin.domain.task.ExportTaskStatus;
import com.enterprise.scaffold.admin.infrastructure.storage.LocalFileStorage;
import com.enterprise.scaffold.admin.infrastructure.task.InMemoryExportTaskRepository;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationEventPublisher;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ExportApplicationServiceTest {

    @TempDir
    Path tempDir;

    @AfterEach
    public void clearUserContext() {
        UserContext.clear();
    }

    private static void loginAs(long userId, boolean superAdmin) {
        LoginUser user = new LoginUser();
        user.setUserId(userId);
        user.setSuperAdmin(superAdmin);
        UserContext.set(user);
    }

    @Test
    public void submitOnlyPublishesEventAndLeavesTaskQueued() {
        loginAs(42L, false);
        InMemoryExportTaskRepository repository = new InMemoryExportTaskRepository();
        RecordingPublisher publisher = new RecordingPublisher();
        ExportApplicationService service = service(repository, publisher, new LocalFileStorage(tempDir.toString()));

        ExportTask task = service.submit(StubHandler.CODE, EmployeeExportQuery.empty());

        assertEquals(ExportTaskStatus.QUEUED, task.snapshot().getStatus());
        assertEquals(0, task.snapshot().getProgressPercent());
        assertEquals(Long.valueOf(42L), task.snapshot().getOwnerId());
        assertFalse(task.snapshot().isOwnerSuperAdmin());
        assertEquals(1, publisher.events.size());
        ExportRequestedEvent event = publisher.events.get(0);
        assertEquals(task.snapshot().getTaskId(), event.getTaskId());
        assertEquals(StubHandler.CODE, event.getExportCode());
        assertTrue(event.getQuery() instanceof EmployeeExportQuery);
        assertEquals(ExportTaskStatus.QUEUED, repository.findById(task.snapshot().getTaskId()).get().snapshot().getStatus());
    }

    @Test
    public void rejectedAsyncSubmissionMarksTaskFailed() {
        loginAs(42L, false);
        InMemoryExportTaskRepository repository = new InMemoryExportTaskRepository();
        ApplicationEventPublisher publisher = new ApplicationEventPublisher() {
            @Override
            public void publishEvent(ApplicationEvent event) {
                throw new RejectedExecutionException("pool full");
            }

            @Override
            public void publishEvent(Object event) {
                throw new RejectedExecutionException("pool full");
            }
        };
        ExportApplicationService service = service(repository, publisher, new LocalFileStorage(tempDir.toString()));

        ExportTask task = service.submit(StubHandler.CODE, EmployeeExportQuery.empty());

        assertEquals(ExportTaskStatus.FAILED, task.snapshot().getStatus());
        assertTrue(task.snapshot().getErrorMessage().contains("线程池已满"));
    }

    @Test
    public void downloadRequiresSuccessAndKeepsFile(@TempDir Path dir) throws Exception {
        loginAs(1L, false);
        InMemoryExportTaskRepository repository = new InMemoryExportTaskRepository();
        LocalFileStorage storage = new LocalFileStorage(dir.toString());
        ExportApplicationService service = service(repository, new RecordingPublisher(), storage);
        ExportTask task = ExportTask.queued(StubHandler.CODE, 1L, false);
        repository.save(task);
        task.markRunning();
        Path file = storage.allocate("company-employee-test.xlsx");
        Files.write(file, "excel".getBytes(StandardCharsets.UTF_8));
        task.succeed(storage.complete(file));

        Path downloaded = service.requireDownloadableFile(task.snapshot().getTaskId());

        assertEquals(file.toAbsolutePath().normalize(), downloaded);
        assertTrue(Files.exists(downloaded));
    }

    @Test
    public void downloadBeforeSuccessIsRejected() {
        loginAs(1L, false);
        InMemoryExportTaskRepository repository = new InMemoryExportTaskRepository();
        ExportApplicationService service = service(repository, new RecordingPublisher(), new LocalFileStorage(tempDir.toString()));
        ExportTask task = ExportTask.queued(StubHandler.CODE, 1L, false);
        repository.save(task);

        assertThrows(ExportNotReadyException.class,
                () -> service.requireDownloadableFile(task.snapshot().getTaskId()));
        assertThrows(ExportTaskNotFoundException.class, () -> service.requireTask("missing"));
    }

    @Test
    public void otherUsersTaskIsNotFoundForQueryAndDownload(@TempDir Path dir) throws Exception {
        InMemoryExportTaskRepository repository = new InMemoryExportTaskRepository();
        LocalFileStorage storage = new LocalFileStorage(dir.toString());
        ExportApplicationService service = service(repository, new RecordingPublisher(), storage);
        ExportTask task = succeededTask(repository, storage, 1L);
        String taskId = task.snapshot().getTaskId();

        loginAs(2L, false);
        assertThrows(ExportTaskNotFoundException.class, () -> service.requireTask(taskId));
        assertThrows(ExportTaskNotFoundException.class, () -> service.requireDownloadableFile(taskId));
    }

    @Test
    public void superAdminCanQueryAndDownloadOtherUsersTask(@TempDir Path dir) throws Exception {
        InMemoryExportTaskRepository repository = new InMemoryExportTaskRepository();
        LocalFileStorage storage = new LocalFileStorage(dir.toString());
        ExportApplicationService service = service(repository, new RecordingPublisher(), storage);
        ExportTask task = succeededTask(repository, storage, 1L);
        String taskId = task.snapshot().getTaskId();

        loginAs(99L, true);
        assertEquals(taskId, service.requireTask(taskId).snapshot().getTaskId());
        assertTrue(Files.exists(service.requireDownloadableFile(taskId)));
    }

    @Test
    public void unauthenticatedSubmitAndQueryAreRejected() {
        InMemoryExportTaskRepository repository = new InMemoryExportTaskRepository();
        ExportApplicationService service = service(repository, new RecordingPublisher(),
                new LocalFileStorage(tempDir.toString()));
        ExportTask task = ExportTask.queued(StubHandler.CODE, 1L, false);
        repository.save(task);

        UserContext.clear();
        BizException submitEx = assertThrows(BizException.class,
                () -> service.submit(StubHandler.CODE, EmployeeExportQuery.empty()));
        assertEquals(ErrorCode.UNAUTHORIZED, submitEx.getErrorCode());
        BizException queryEx = assertThrows(BizException.class,
                () -> service.requireTask(task.snapshot().getTaskId()));
        assertEquals(ErrorCode.UNAUTHORIZED, queryEx.getErrorCode());
    }

    private static ExportTask succeededTask(InMemoryExportTaskRepository repository,
                                            LocalFileStorage storage, long ownerId) throws Exception {
        ExportTask task = ExportTask.queued(StubHandler.CODE, ownerId, false);
        repository.save(task);
        task.markRunning();
        Path file = storage.allocate("company-employee-owner-" + ownerId + ".xlsx");
        Files.write(file, "excel".getBytes(StandardCharsets.UTF_8));
        task.succeed(storage.complete(file));
        return task;
    }

    private static ExportApplicationService service(InMemoryExportTaskRepository repository,
                                                    ApplicationEventPublisher publisher,
                                                    LocalFileStorage storage) {
        ExportHandlerRegistry registry = new ExportHandlerRegistry(
                Collections.<PagedExportHandler<?, ?>>singletonList(new StubHandler()));
        ExportDefinitionRegistry definitions = new ExportDefinitionRegistry(
                registry,
                Collections.<PagedExportHandler<?, ?>>singletonList(new StubHandler()),
                null,
                null);
        return new ExportApplicationService(repository, definitions, publisher, storage);
    }

    private static final class RecordingPublisher implements ApplicationEventPublisher {
        private final List<ExportRequestedEvent> events = new ArrayList<ExportRequestedEvent>();

        @Override
        public void publishEvent(ApplicationEvent event) {
            events.add((ExportRequestedEvent) event);
        }

        @Override
        public void publishEvent(Object event) {
            events.add((ExportRequestedEvent) event);
        }
    }

    private static final class StubHandler implements PagedExportHandler<EmployeeExportQuery, String> {
        private static final String CODE = "company-employee";

        @Override
        public String code() {
            return CODE;
        }

        @Override
        public Class<EmployeeExportQuery> queryType() {
            return EmployeeExportQuery.class;
        }

        @Override
        public Class<String> rowType() {
            return String.class;
        }

        @Override
        public String sheetName() {
            return "员工";
        }

        @Override
        public String fileNamePrefix() {
            return "company-employee";
        }

        @Override
        public long count(EmployeeExportQuery query) {
            return 0L;
        }

        @Override
        public List<String> fetchPage(EmployeeExportQuery query, int pageNo, int pageSize) {
            return Collections.emptyList();
        }
    }
}
