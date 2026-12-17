package com.enterprise.scaffold.common.approval;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.api.PageResponse;
import com.enterprise.scaffold.common.approval.mapper.ApprovalFlowMapper;
import com.enterprise.scaffold.common.approval.mapper.ApprovalRecordMapper;
import com.enterprise.scaffold.common.approval.mapper.ApprovalTodoMapper;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 覆盖六个动作的状态流转与待办变化。
 */
public class ApprovalFlowServiceImplTest {
    private static final Long APPLICANT = 1L;
    private static final Long HANDLER_A = 2L;
    private static final Long HANDLER_B = 3L;
    private static final Long OUTSIDER = 9L;

    private ApprovalFlowMapper flowMapper;
    private ApprovalRecordMapper recordMapper;
    private ApprovalTodoMapper todoMapper;
    private ApprovalFlowServiceImpl service;

    private final AtomicLong flowIdSeq = new AtomicLong(100);
    private final AtomicLong todoIdSeq = new AtomicLong(200);
    private final AtomicLong recordIdSeq = new AtomicLong(300);

    private ApprovalFlowDO storedFlow;
    private final List<ApprovalTodoDO> storedTodos = new ArrayList<ApprovalTodoDO>();
    private final List<ApprovalRecordDO> storedRecords = new ArrayList<ApprovalRecordDO>();

    @BeforeEach
    public void setUp() {
        flowMapper = Mockito.mock(ApprovalFlowMapper.class);
        recordMapper = Mockito.mock(ApprovalRecordMapper.class);
        todoMapper = Mockito.mock(ApprovalTodoMapper.class);
        service = new ApprovalFlowServiceImpl(flowMapper, recordMapper, todoMapper);
        storedFlow = null;
        storedTodos.clear();
        storedRecords.clear();

        when(flowMapper.insert(any(ApprovalFlowDO.class))).thenAnswer(new Answer<Integer>() {
            @Override
            public Integer answer(InvocationOnMock invocation) {
                ApprovalFlowDO flow = invocation.getArgument(0);
                flow.setId(flowIdSeq.incrementAndGet());
                storedFlow = copyFlow(flow);
                return 1;
            }
        });
        when(flowMapper.update(any(ApprovalFlowDO.class), any(Wrapper.class))).thenAnswer(new Answer<Integer>() {
            @Override
            public Integer answer(InvocationOnMock invocation) {
                ApprovalFlowDO flow = invocation.getArgument(0);
                if (storedFlow == null || !storedFlow.getId().equals(flow.getId())) {
                    return 0;
                }
                Integer expectedOld = flow.getVersion() - 1;
                if (!expectedOld.equals(storedFlow.getVersion())) {
                    return 0;
                }
                storedFlow = copyFlow(flow);
                return 1;
            }
        });
        when(flowMapper.selectById(any())).thenAnswer(new Answer<ApprovalFlowDO>() {
            @Override
            public ApprovalFlowDO answer(InvocationOnMock invocation) {
                Long id = invocation.getArgument(0);
                if (storedFlow != null && storedFlow.getId().equals(id)) {
                    return copyFlow(storedFlow);
                }
                return null;
            }
        });
        when(flowMapper.selectList(any(LambdaQueryWrapper.class))).thenAnswer(new Answer<List<ApprovalFlowDO>>() {
            @Override
            public List<ApprovalFlowDO> answer(InvocationOnMock invocation) {
                if (storedFlow == null) {
                    return Collections.emptyList();
                }
                ApprovalFlowStatus status = ApprovalFlowStatus.fromCode(storedFlow.getStatus());
                if (!status.isOpen()) {
                    return Collections.emptyList();
                }
                return Collections.singletonList(copyFlow(storedFlow));
            }
        });
        when(flowMapper.selectOne(any(LambdaQueryWrapper.class))).thenAnswer(new Answer<ApprovalFlowDO>() {
            @Override
            public ApprovalFlowDO answer(InvocationOnMock invocation) {
                return storedFlow == null ? null : copyFlow(storedFlow);
            }
        });
        when(flowMapper.selectBatchIds(any())).thenAnswer(new Answer<List<ApprovalFlowDO>>() {
            @Override
            public List<ApprovalFlowDO> answer(InvocationOnMock invocation) {
                if (storedFlow == null) {
                    return Collections.emptyList();
                }
                return Collections.singletonList(copyFlow(storedFlow));
            }
        });

        when(todoMapper.insert(any(ApprovalTodoDO.class))).thenAnswer(new Answer<Integer>() {
            @Override
            public Integer answer(InvocationOnMock invocation) {
                ApprovalTodoDO todo = invocation.getArgument(0);
                todo.setId(todoIdSeq.incrementAndGet());
                storedTodos.add(copyTodo(todo));
                return 1;
            }
        });
        when(todoMapper.selectList(any(LambdaQueryWrapper.class))).thenAnswer(new Answer<List<ApprovalTodoDO>>() {
            @Override
            public List<ApprovalTodoDO> answer(InvocationOnMock invocation) {
                // 简化：返回当前 PENDING；finish/cancel 会按 assignee 过滤在服务内再筛，这里返回全部 PENDING 副本
                List<ApprovalTodoDO> pending = new ArrayList<ApprovalTodoDO>();
                for (ApprovalTodoDO todo : storedTodos) {
                    if (ApprovalTodoStatus.PENDING.name().equals(todo.getStatus())) {
                        pending.add(copyTodo(todo));
                    }
                }
                return pending;
            }
        });
        when(todoMapper.updateById(any(ApprovalTodoDO.class))).thenAnswer(new Answer<Integer>() {
            @Override
            public Integer answer(InvocationOnMock invocation) {
                ApprovalTodoDO updated = invocation.getArgument(0);
                for (int i = 0; i < storedTodos.size(); i++) {
                    if (storedTodos.get(i).getId().equals(updated.getId())) {
                        storedTodos.set(i, copyTodo(updated));
                        return 1;
                    }
                }
                return 0;
            }
        });
        when(todoMapper.selectPage(any(Page.class), any(Wrapper.class))).thenAnswer(new Answer<Page<ApprovalTodoDO>>() {
            @Override
            @SuppressWarnings("unchecked")
            public Page<ApprovalTodoDO> answer(InvocationOnMock invocation) {
                Page<ApprovalTodoDO> page = invocation.getArgument(0);
                List<ApprovalTodoDO> mine = new ArrayList<ApprovalTodoDO>();
                for (ApprovalTodoDO todo : storedTodos) {
                    mine.add(copyTodo(todo));
                }
                page.setRecords(mine);
                page.setTotal(mine.size());
                return page;
            }
        });

        when(recordMapper.insert(any(ApprovalRecordDO.class))).thenAnswer(new Answer<Integer>() {
            @Override
            public Integer answer(InvocationOnMock invocation) {
                ApprovalRecordDO record = invocation.getArgument(0);
                record.setId(recordIdSeq.incrementAndGet());
                storedRecords.add(record);
                return 1;
            }
        });
        when(recordMapper.selectList(any(LambdaQueryWrapper.class))).thenAnswer(new Answer<List<ApprovalRecordDO>>() {
            @Override
            public List<ApprovalRecordDO> answer(InvocationOnMock invocation) {
                return new ArrayList<ApprovalRecordDO>(storedRecords);
            }
        });
    }

    @AfterEach
    public void tearDown() {
        UserContext.clear();
    }

    @Test
    public void submitCreatesApprovingFlowAndPendingTodo() {
        loginAs(APPLICANT);
        SubmitApprovalCommand cmd = submitCmd("LEAVE", "L-1", "请假申请", HANDLER_A);
        ApprovalFlowView view = service.submit(cmd);

        assertEquals(ApprovalFlowStatus.APPROVING.name(), view.getStatus());
        assertEquals(HANDLER_A, view.getCurrentHandlerId());
        assertEquals(APPLICANT, view.getApplicantId());
        assertEquals(1, pendingCountFor(HANDLER_A));
        assertEquals(ApprovalAction.SUBMIT.name(), storedRecords.get(0).getAction());
    }

    @Test
    public void submitNextMovesHandlerAndTodos() {
        loginAs(APPLICANT);
        ApprovalFlowView submitted = service.submit(submitCmd("LEAVE", "L-2", "请假", HANDLER_A));
        assertEquals(1, pendingCountFor(HANDLER_A));

        loginAs(HANDLER_A);
        ApprovalFlowView next = service.submitNext(submitted.getId(), HANDLER_B, "请 B 继续审");
        assertEquals(ApprovalFlowStatus.APPROVING.name(), next.getStatus());
        assertEquals(HANDLER_B, next.getCurrentHandlerId());
        assertEquals(0, pendingCountFor(HANDLER_A));
        assertEquals(1, doneCountFor(HANDLER_A));
        assertEquals(1, pendingCountFor(HANDLER_B));
    }

    @Test
    public void approveEndsFlowAndClosesTodoAsDone() {
        loginAs(APPLICANT);
        Long flowId = service.submit(submitCmd("LEAVE", "L-3", "请假", HANDLER_A)).getId();

        loginAs(HANDLER_A);
        ApprovalFlowView approved = service.approve(flowId, "同意");
        assertEquals(ApprovalFlowStatus.APPROVED.name(), approved.getStatus());
        assertEquals(0, pendingCountFor(HANDLER_A));
        assertEquals(1, doneCountFor(HANDLER_A));
        assertEquals(0, cancelledCount());
    }

    @Test
    public void returnToApplicantCreatesTodoForApplicant() {
        loginAs(APPLICANT);
        Long flowId = service.submit(submitCmd("LEAVE", "L-4", "请假", HANDLER_A)).getId();

        loginAs(HANDLER_A);
        ApprovalFlowView returned = service.returnToApplicant(flowId, "请补充材料");
        assertEquals(ApprovalFlowStatus.RETURNED.name(), returned.getStatus());
        assertEquals(APPLICANT, returned.getCurrentHandlerId());
        assertEquals(1, doneCountFor(HANDLER_A));
        assertEquals(1, pendingCountFor(APPLICANT));
    }

    @Test
    public void resubmitAfterReturnGoesApprovingAgain() {
        loginAs(APPLICANT);
        Long flowId = service.submit(submitCmd("LEAVE", "L-5", "请假", HANDLER_A)).getId();
        loginAs(HANDLER_A);
        service.returnToApplicant(flowId, "退回");

        loginAs(APPLICANT);
        ApprovalFlowView again = service.submit(submitCmd("LEAVE", "L-5", "请假-修订", HANDLER_B));
        assertEquals(flowId, again.getId());
        assertEquals(ApprovalFlowStatus.APPROVING.name(), again.getStatus());
        assertEquals(HANDLER_B, again.getCurrentHandlerId());
        assertEquals(0, pendingCountFor(APPLICANT));
        assertEquals(1, pendingCountFor(HANDLER_B));
    }

    @Test
    public void rejectCancelsRemainingPending() {
        loginAs(APPLICANT);
        Long flowId = service.submit(submitCmd("LEAVE", "L-6", "请假", HANDLER_A)).getId();
        loginAs(HANDLER_A);
        ApprovalFlowView rejected = service.reject(flowId, "不符合规定");
        assertEquals(ApprovalFlowStatus.REJECTED.name(), rejected.getStatus());
        assertEquals(1, doneCountFor(HANDLER_A));
        assertEquals(0, pendingCountFor(HANDLER_A));
    }

    @Test
    public void withdrawCancelsPendingTodos() {
        loginAs(APPLICANT);
        Long flowId = service.submit(submitCmd("LEAVE", "L-7", "请假", HANDLER_A)).getId();
        ApprovalFlowView withdrawn = service.withdraw(flowId, "不请了");
        assertEquals(ApprovalFlowStatus.WITHDRAWN.name(), withdrawn.getStatus());
        assertEquals(1, cancelledCount());
        assertEquals(0, pendingCountFor(HANDLER_A));
    }

    @Test
    public void approvingCannotSubmitAgain() {
        loginAs(APPLICANT);
        service.submit(submitCmd("LEAVE", "L-8", "请假", HANDLER_A));
        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.submit(submitCmd("LEAVE", "L-8", "请假", HANDLER_B));
            }
        });
        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
    }

    @Test
    public void nonHandlerCannotApprove() {
        loginAs(APPLICANT);
        final Long flowId = service.submit(submitCmd("LEAVE", "L-9", "请假", HANDLER_A)).getId();
        loginAs(HANDLER_B);
        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.approve(flowId, "越权");
            }
        });
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
    }

    @Test
    public void listRecordsAndPageTodos() {
        loginAs(APPLICANT);
        Long flowId = service.submit(submitCmd("LEAVE", "L-10", "请假", HANDLER_A)).getId();
        assertEquals(1, service.listRecords(flowId).size());

        loginAs(HANDLER_A);
        PageResponse<ApprovalTodoView> page = service.pageMyTodos("PENDING", 1, 10);
        assertTrue(page.getTotal() >= 1);
        assertEquals(ApprovalTodoStatus.PENDING.name(), page.getRecords().get(0).getStatus());
    }

    // ---------- 禁自批 ----------

    @Test
    public void submitFirstHandlerCannotBeApplicant() {
        loginAs(APPLICANT);
        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.submit(submitCmd("LEAVE", "L-SELF-0", "请假", APPLICANT));
            }
        });
        assertEquals(ErrorCode.BAD_REQUEST, ex.getErrorCode());
        assertNull(storedFlow);
    }

    @Test
    public void submitNextToApplicantIsRejected() {
        loginAs(APPLICANT);
        final Long flowId = service.submit(submitCmd("LEAVE", "L-SELF-1", "请假", HANDLER_A)).getId();

        loginAs(HANDLER_A);
        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.submitNext(flowId, APPLICANT, "转回发起人自己审");
            }
        });
        assertEquals(ErrorCode.BAD_REQUEST, ex.getErrorCode());
        // 流程不受影响：仍在审批中、当前处理人还是 A、A 的待办还在、没有给发起人建待办
        assertEquals(ApprovalFlowStatus.APPROVING.name(), storedFlow.getStatus());
        assertEquals(HANDLER_A, storedFlow.getCurrentHandlerId());
        assertEquals(1, pendingCountFor(HANDLER_A));
        assertEquals(0, pendingCountFor(APPLICANT));
        assertEquals(1, storedRecords.size());
    }

    @Test
    public void applicantCannotApproveOwnFlowEvenWhenCurrentHandler() {
        loginAs(APPLICANT);
        final Long flowId = service.submit(submitCmd("LEAVE", "L-SELF-2", "请假", HANDLER_A)).getId();
        // 模拟历史脏数据：待办 / 当前处理人已被转给发起人自己
        storedFlow.setCurrentHandlerId(APPLICANT);

        loginAs(APPLICANT);
        BizException approve = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.approve(flowId, "自己批自己");
            }
        });
        assertEquals(ErrorCode.FORBIDDEN, approve.getErrorCode());

        BizException reject = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.reject(flowId, "自己拒自己");
            }
        });
        assertEquals(ErrorCode.FORBIDDEN, reject.getErrorCode());

        BizException returned = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.returnToApplicant(flowId, "自己退回自己");
            }
        });
        assertEquals(ErrorCode.FORBIDDEN, returned.getErrorCode());

        BizException next = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.submitNext(flowId, HANDLER_B, "发起人转交");
            }
        });
        assertEquals(ErrorCode.FORBIDDEN, next.getErrorCode());

        // 四个动作都被拦下，流程状态与流水不变
        assertEquals(ApprovalFlowStatus.APPROVING.name(), storedFlow.getStatus());
        assertEquals(1, storedRecords.size());
    }

    @Test
    public void applicantCannotApproveOwnFlowWhenNotCurrentHandler() {
        loginAs(APPLICANT);
        final Long flowId = service.submit(submitCmd("LEAVE", "L-SELF-3", "请假", HANDLER_A)).getId();
        // 发起人直接调审批接口（当前处理人是 A）
        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.approve(flowId, "发起人直接审批");
            }
        });
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        assertEquals(ApprovalFlowStatus.APPROVING.name(), storedFlow.getStatus());
    }

    @Test
    public void normalChainSubmitNextThenApproveStillWorks() {
        loginAs(APPLICANT);
        Long flowId = service.submit(submitCmd("LEAVE", "L-SELF-4", "请假", HANDLER_A)).getId();
        loginAs(HANDLER_A);
        service.submitNext(flowId, HANDLER_B, "请 B 继续审");
        loginAs(HANDLER_B);
        ApprovalFlowView approved = service.approve(flowId, "同意");
        assertEquals(ApprovalFlowStatus.APPROVED.name(), approved.getStatus());
        assertEquals(1, doneCountFor(HANDLER_A));
        assertEquals(1, doneCountFor(HANDLER_B));
    }

    // ---------- 查看流程的水平权限 ----------

    @Test
    public void viewAllowedForApplicantCurrentHandlerRecordParticipantAndSuperAdmin() {
        // 发起人 1 -> A(2) -> 提交下一手 B(3)；A 之后既不是发起人也不是当前处理人，但在流水里出现过
        loginAs(APPLICANT);
        Long flowId = service.submit(submitCmd("LEAVE", "L-VIEW", "请假", HANDLER_A)).getId();
        loginAs(HANDLER_A);
        service.submitNext(flowId, HANDLER_B, "请 B 继续");

        loginAs(APPLICANT);
        assertEquals(flowId, service.getFlow(flowId).getId());
        assertEquals(flowId, service.getFlowByBiz("LEAVE", "L-VIEW").getId());
        assertEquals(2, service.listRecords(flowId).size());

        loginAs(HANDLER_B); // 当前处理人
        assertEquals(flowId, service.getFlow(flowId).getId());
        assertEquals(2, service.listRecords(flowId).size());

        loginAs(HANDLER_A); // 流水参与人
        assertEquals(flowId, service.getFlow(flowId).getId());
        assertEquals(flowId, service.getFlowByBiz("LEAVE", "L-VIEW").getId());
        assertEquals(2, service.listRecords(flowId).size());

        loginAsSuperAdmin(OUTSIDER);
        assertEquals(flowId, service.getFlow(flowId).getId());
        assertEquals(flowId, service.getFlowByBiz("LEAVE", "L-VIEW").getId());
        assertEquals(2, service.listRecords(flowId).size());
    }

    @Test
    public void viewDeniedForUnrelatedUser() {
        loginAs(APPLICANT);
        final Long flowId = service.submit(submitCmd("LEAVE", "L-VIEW-2", "请假", HANDLER_A)).getId();

        loginAs(OUTSIDER);
        BizException detail = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.getFlow(flowId);
            }
        });
        assertEquals(ErrorCode.HORIZONTAL_FORBIDDEN, detail.getErrorCode());

        BizException byBiz = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.getFlowByBiz("LEAVE", "L-VIEW-2");
            }
        });
        assertEquals(ErrorCode.HORIZONTAL_FORBIDDEN, byBiz.getErrorCode());

        BizException records = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.listRecords(flowId);
            }
        });
        assertEquals(ErrorCode.HORIZONTAL_FORBIDDEN, records.getErrorCode());
    }

    @Test
    public void viewMissingFlowStillNotFound() {
        loginAs(OUTSIDER);
        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.getFlow(999999L);
            }
        });
        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
    }

    // ---------- 撤回：服务内只有发起人能撤回 ----------

    @Test
    public void nonApplicantCannotWithdraw() {
        loginAs(APPLICANT);
        final Long flowId = service.submit(submitCmd("LEAVE", "L-WD", "请假", HANDLER_A)).getId();
        loginAs(HANDLER_A);
        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.withdraw(flowId, "我不是发起人");
            }
        });
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        assertEquals(ApprovalFlowStatus.APPROVING.name(), storedFlow.getStatus());
    }

    // ---------- 唯一索引冲突转业务冲突 ----------

    @Test
    public void concurrentInsertUniqueViolationBecomesConflict() {
        loginAs(APPLICANT);
        // 模拟并发：应用层检查时没看到未结束流程（selectList 返回空），插入时被唯一索引拦住
        when(flowMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.<ApprovalFlowDO>emptyList());
        when(flowMapper.insert(any(ApprovalFlowDO.class))).thenThrow(
                new org.springframework.dao.DuplicateKeyException(
                        "### Error updating database. Cause: java.sql.SQLIntegrityConstraintViolationException: "
                                + "Duplicate entry 'LEAVE-L-RACE' for key 'uk_approval_flow_open_biz'"));
        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.submit(submitCmd("LEAVE", "L-RACE", "请假", HANDLER_A));
            }
        });
        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
        assertEquals(ApprovalFlowServiceImpl.OPEN_FLOW_CONFLICT_MESSAGE, ex.getMessage());
    }

    @Test
    public void otherInsertFailureIsNotSwallowed() {
        loginAs(APPLICANT);
        when(flowMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.<ApprovalFlowDO>emptyList());
        when(flowMapper.insert(any(ApprovalFlowDO.class))).thenThrow(
                new org.springframework.dao.DataIntegrityViolationException("Column 'title' cannot be null"));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                new org.junit.jupiter.api.function.Executable() {
                    @Override
                    public void execute() {
                        service.submit(submitCmd("LEAVE", "L-OTHER", "请假", HANDLER_A));
                    }
                });
    }

    private void loginAs(Long userId) {
        LoginUser user = new LoginUser();
        user.setUserId(userId);
        user.setUsername("u" + userId);
        user.setSuperAdmin(false);
        UserContext.set(user);
    }

    private void loginAsSuperAdmin(Long userId) {
        loginAs(userId);
        UserContext.require().setSuperAdmin(true);
    }

    private SubmitApprovalCommand submitCmd(String bizType, String bizId, String title, Long firstHandlerId) {
        SubmitApprovalCommand cmd = new SubmitApprovalCommand();
        cmd.setBizType(bizType);
        cmd.setBizId(bizId);
        cmd.setTitle(title);
        cmd.setFirstHandlerId(firstHandlerId);
        cmd.setOpinion("请审批");
        return cmd;
    }

    private int pendingCountFor(Long userId) {
        int n = 0;
        for (ApprovalTodoDO todo : storedTodos) {
            if (userId.equals(todo.getAssigneeId())
                    && ApprovalTodoStatus.PENDING.name().equals(todo.getStatus())) {
                n++;
            }
        }
        return n;
    }

    private int doneCountFor(Long userId) {
        int n = 0;
        for (ApprovalTodoDO todo : storedTodos) {
            if (userId.equals(todo.getAssigneeId())
                    && ApprovalTodoStatus.DONE.name().equals(todo.getStatus())) {
                n++;
            }
        }
        return n;
    }

    private int cancelledCount() {
        int n = 0;
        for (ApprovalTodoDO todo : storedTodos) {
            if (ApprovalTodoStatus.CANCELLED.name().equals(todo.getStatus())) {
                n++;
            }
        }
        return n;
    }

    private ApprovalFlowDO copyFlow(ApprovalFlowDO src) {
        ApprovalFlowDO t = new ApprovalFlowDO();
        t.setId(src.getId());
        t.setBizType(src.getBizType());
        t.setBizId(src.getBizId());
        t.setTitle(src.getTitle());
        t.setApplicantId(src.getApplicantId());
        t.setCurrentHandlerId(src.getCurrentHandlerId());
        t.setStatus(src.getStatus());
        t.setVersion(src.getVersion());
        t.setCreatedTime(src.getCreatedTime());
        t.setUpdatedTime(src.getUpdatedTime());
        return t;
    }

    private ApprovalTodoDO copyTodo(ApprovalTodoDO src) {
        ApprovalTodoDO t = new ApprovalTodoDO();
        t.setId(src.getId());
        t.setFlowId(src.getFlowId());
        t.setAssigneeId(src.getAssigneeId());
        t.setTitle(src.getTitle());
        t.setStatus(src.getStatus());
        t.setCreatedTime(src.getCreatedTime());
        t.setFinishedTime(src.getFinishedTime());
        return t;
    }
}
