package com.enterprise.scaffold.admin.application;

import com.enterprise.scaffold.admin.domain.auth.AuthGateway;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.approval.ApprovalFlowService;
import com.enterprise.scaffold.common.approval.ApprovalFlowView;
import com.enterprise.scaffold.common.approval.SubmitApprovalCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 处理人资格校验：firstHandlerId / nextHandlerId 必须存在、已启用且有审批权限
 * （由 {@link AuthGateway#isEligibleApprovalHandler(Long)} 判断），否则不进入流程服务。
 */
public class ApprovalApplicationServiceTest {
    private static final Long ELIGIBLE_HANDLER = 2L;
    private static final Long INELIGIBLE_HANDLER = 99L;

    private ApprovalFlowService approvalFlowService;
    private AuthGateway authGateway;
    private ApprovalApplicationService service;

    @BeforeEach
    public void setUp() {
        approvalFlowService = Mockito.mock(ApprovalFlowService.class);
        authGateway = Mockito.mock(AuthGateway.class);
        service = new ApprovalApplicationService(approvalFlowService, authGateway);
    }

    @Test
    public void submitRejectsIneligibleFirstHandler() {
        // 用户不存在 / 已停用 / 无审批权限时网关返回 false
        when(authGateway.isEligibleApprovalHandler(INELIGIBLE_HANDLER)).thenReturn(false);
        final SubmitApprovalCommand cmd = submitCmd(INELIGIBLE_HANDLER);

        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.submit(cmd);
            }
        });
        assertEquals(ErrorCode.BAD_REQUEST, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("第一手处理人"));
        verify(approvalFlowService, never()).submit(any(SubmitApprovalCommand.class));
    }

    @Test
    public void submitNextRejectsIneligibleNextHandler() {
        when(authGateway.isEligibleApprovalHandler(INELIGIBLE_HANDLER)).thenReturn(false);

        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.submitNext(100L, INELIGIBLE_HANDLER, "转给不存在的人");
            }
        });
        assertEquals(ErrorCode.BAD_REQUEST, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("下一手处理人"));
        verify(approvalFlowService, never()).submitNext(anyLong(), anyLong(), anyString());
    }

    @Test
    public void submitRejectsMissingFirstHandlerWithoutCallingGateway() {
        final SubmitApprovalCommand cmd = submitCmd(null);
        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.submit(cmd);
            }
        });
        assertEquals(ErrorCode.BAD_REQUEST, ex.getErrorCode());
        verify(authGateway, never()).isEligibleApprovalHandler(anyLong());
        verify(approvalFlowService, never()).submit(any(SubmitApprovalCommand.class));
    }

    @Test
    public void submitNextRejectsMissingNextHandlerWithoutCallingGateway() {
        BizException ex = assertThrows(BizException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                service.submitNext(100L, null, "没指定下一手");
            }
        });
        assertEquals(ErrorCode.BAD_REQUEST, ex.getErrorCode());
        verify(authGateway, never()).isEligibleApprovalHandler(anyLong());
        verify(approvalFlowService, never()).submitNext(anyLong(), anyLong(), anyString());
    }

    @Test
    public void submitDelegatesWhenFirstHandlerEligible() {
        when(authGateway.isEligibleApprovalHandler(ELIGIBLE_HANDLER)).thenReturn(true);
        ApprovalFlowView expected = new ApprovalFlowView();
        SubmitApprovalCommand cmd = submitCmd(ELIGIBLE_HANDLER);
        when(approvalFlowService.submit(cmd)).thenReturn(expected);

        assertSame(expected, service.submit(cmd));
        verify(approvalFlowService).submit(cmd);
    }

    @Test
    public void submitNextDelegatesWhenNextHandlerEligible() {
        when(authGateway.isEligibleApprovalHandler(ELIGIBLE_HANDLER)).thenReturn(true);
        ApprovalFlowView expected = new ApprovalFlowView();
        when(approvalFlowService.submitNext(100L, ELIGIBLE_HANDLER, "请继续审")).thenReturn(expected);

        assertSame(expected, service.submitNext(100L, ELIGIBLE_HANDLER, "请继续审"));
        verify(approvalFlowService).submitNext(100L, ELIGIBLE_HANDLER, "请继续审");
    }

    private SubmitApprovalCommand submitCmd(Long firstHandlerId) {
        SubmitApprovalCommand cmd = new SubmitApprovalCommand();
        cmd.setBizType("LEAVE");
        cmd.setBizId("L-1");
        cmd.setTitle("请假申请");
        cmd.setFirstHandlerId(firstHandlerId);
        cmd.setOpinion("请审批");
        return cmd;
    }
}
