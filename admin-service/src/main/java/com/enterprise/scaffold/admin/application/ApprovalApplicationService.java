package com.enterprise.scaffold.admin.application;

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
 */
@Service
public class ApprovalApplicationService {
    private final ApprovalFlowService approvalFlowService;

    public ApprovalApplicationService(ApprovalFlowService approvalFlowService) {
        this.approvalFlowService = approvalFlowService;
    }

    public ApprovalFlowView submit(SubmitApprovalCommand command) {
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
}
