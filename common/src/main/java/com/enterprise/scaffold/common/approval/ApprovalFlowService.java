package com.enterprise.scaffold.common.approval;

import com.enterprise.scaffold.common.api.PageResponse;

import java.util.List;

/**
 * 公共审批流服务：提交、撤回、审批、退回、拒绝、提交下一手；本系统移动端待办。
 * 操作人取自 {@link com.enterprise.scaffold.common.security.UserContext}。
 */
public interface ApprovalFlowService {

    /**
     * 发起人提交；若同 biz 存在已退回流程则重新提交；审批中不可重复提交。
     */
    ApprovalFlowView submit(SubmitApprovalCommand command);

    /** 发起人撤回，仅审批中。 */
    ApprovalFlowView withdraw(Long flowId, String opinion);

    /** 当前处理人审批通过并结束。 */
    ApprovalFlowView approve(Long flowId, String opinion);

    /** 当前处理人退回给发起人。 */
    ApprovalFlowView returnToApplicant(Long flowId, String opinion);

    /** 当前处理人拒绝并结束。 */
    ApprovalFlowView reject(Long flowId, String opinion);

    /** 当前处理人提交下一手（指定下一个人）。 */
    ApprovalFlowView submitNext(Long flowId, Long nextHandlerId, String opinion);

    ApprovalFlowView getFlow(Long flowId);

    ApprovalFlowView getFlowByBiz(String bizType, String bizId);

    List<ApprovalRecordView> listRecords(Long flowId);

    /**
     * 当前登录用户的待办分页。status 为空查全部，可传 PENDING / DONE / CANCELLED。
     */
    PageResponse<ApprovalTodoView> pageMyTodos(String status, int pageNo, int pageSize);
}
