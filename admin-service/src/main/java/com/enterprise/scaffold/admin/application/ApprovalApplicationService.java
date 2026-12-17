package com.enterprise.scaffold.admin.application;

import com.enterprise.scaffold.admin.domain.auth.AuthGateway;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.api.PageResponse;
import com.enterprise.scaffold.common.approval.ApprovalFlowService;
import com.enterprise.scaffold.common.approval.ApprovalFlowView;
import com.enterprise.scaffold.common.approval.ApprovalRecordView;
import com.enterprise.scaffold.common.approval.ApprovalTodoView;
import com.enterprise.scaffold.common.approval.SubmitApprovalCommand;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 审批流应用服务：薄封装 common 中的 {@link ApprovalFlowService}，供接口层调用。
 * <p>
 * common 层无法访问用户 / 权限数据，处理人资格（用户存在、已启用且有审批权限）
 * 在本层提交 / 转交前通过 {@link AuthGateway#isEligibleApprovalHandler(Long)} 校验；
 * 禁自批等流程规则仍由 common 层兜底。
 */
@Service
public class ApprovalApplicationService {
    private final ApprovalFlowService approvalFlowService;
    private final AuthGateway authGateway;

    public ApprovalApplicationService(ApprovalFlowService approvalFlowService, AuthGateway authGateway) {
        this.approvalFlowService = approvalFlowService;
        this.authGateway = authGateway;
    }

    public ApprovalFlowView submit(SubmitApprovalCommand command) {
        if (command == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "提交参数不能为空");
        }
        requireEligibleHandler(command.getFirstHandlerId(), "第一手");
        return approvalFlowService.submit(command);
    }

    public ApprovalFlowView withdraw(Long flowId, String opinion) {
        return approvalFlowService.withdraw(flowId, opinion);
    }

    public ApprovalFlowView approve(Long flowId, String opinion) {
        return approvalFlowService.approve(flowId, opinion);
    }

    public ApprovalFlowView returnToApplicant(Long flowId, String opinion) {
        return approvalFlowService.returnToApplicant(flowId, opinion);
    }

    public ApprovalFlowView reject(Long flowId, String opinion) {
        return approvalFlowService.reject(flowId, opinion);
    }

    public ApprovalFlowView submitNext(Long flowId, Long nextHandlerId, String opinion) {
        requireEligibleHandler(nextHandlerId, "下一手");
        return approvalFlowService.submitNext(flowId, nextHandlerId, opinion);
    }

    public ApprovalFlowView getFlow(Long flowId) {
        return approvalFlowService.getFlow(flowId);
    }

    public ApprovalFlowView getFlowByBiz(String bizType, String bizId) {
        return approvalFlowService.getFlowByBiz(bizType, bizId);
    }

    public List<ApprovalRecordView> listRecords(Long flowId) {
        return approvalFlowService.listRecords(flowId);
    }

    public PageResponse<ApprovalTodoView> pageMyTodos(String status, int pageNo, int pageSize) {
        return approvalFlowService.pageMyTodos(status, pageNo, pageSize);
    }

    /**
     * 处理人必须存在、已启用且有审批权限，否则不允许把待办转给他。
     * handlerId 为空 / 不合法与资格不符分别给出明确的业务错误。
     */
    private void requireEligibleHandler(Long handlerId, String label) {
        if (handlerId == null || handlerId.longValue() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "必须指定" + label + "处理人");
        }
        if (!authGateway.isEligibleApprovalHandler(handlerId)) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    label + "处理人不存在、已停用或没有审批权限");
        }
    }
}
