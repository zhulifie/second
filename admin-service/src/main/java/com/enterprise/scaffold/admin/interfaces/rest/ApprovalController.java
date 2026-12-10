package com.enterprise.scaffold.admin.interfaces.rest;

import com.enterprise.scaffold.admin.application.ApprovalApplicationService;
import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.api.PageRequest;
import com.enterprise.scaffold.common.api.PageResponse;
import com.enterprise.scaffold.common.approval.ApprovalFlowView;
import com.enterprise.scaffold.common.approval.ApprovalRecordView;
import com.enterprise.scaffold.common.approval.ApprovalTodoView;
import com.enterprise.scaffold.common.approval.SubmitApprovalCommand;
import com.enterprise.scaffold.common.security.RequirePermission;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 公共审批流 HTTP 接口（后台 + 移动端待办共用同一套服务）。
 */
@RestController
@RequestMapping("/api/approvals")
@Validated
public class ApprovalController {
    private final ApprovalApplicationService approvalApplicationService;

    public ApprovalController(ApprovalApplicationService approvalApplicationService) {
        this.approvalApplicationService = approvalApplicationService;
    }

    /** 发起人提交 / 退回后重新提交 */
    @PostMapping("/submit")
    @RequirePermission({"approval:submit"})
    public ApiResponse<ApprovalFlowView> submit(@Valid @RequestBody SubmitRequest request) {
        SubmitApprovalCommand command = new SubmitApprovalCommand();
        command.setBizType(request.getBizType());
        command.setBizId(request.getBizId());
        command.setTitle(request.getTitle());
        command.setFirstHandlerId(request.getFirstHandlerId());
        command.setOpinion(request.getOpinion());
        return ApiResponse.ok(approvalApplicationService.submit(command));
    }

    /** 发起人撤回。approval:operate 或 approval:submit 任一即可；服务内再校验只有发起人、仅审批中 */
    @PostMapping("/{flowId}/withdraw")
    @RequirePermission({"approval:operate", "approval:submit"})
    public ApiResponse<ApprovalFlowView> withdraw(@PathVariable Long flowId,
                                                  @RequestBody(required = false) OpinionRequest request) {
        String opinion = request == null ? null : request.getOpinion();
        return ApiResponse.ok(approvalApplicationService.withdraw(flowId, opinion));
    }

    /** 当前处理人审批通过并结束 */
    @PostMapping("/{flowId}/approve")
    @RequirePermission({"approval:operate"})
    public ApiResponse<ApprovalFlowView> approve(@PathVariable Long flowId,
                                                 @RequestBody(required = false) OpinionRequest request) {
        String opinion = request == null ? null : request.getOpinion();
        return ApiResponse.ok(approvalApplicationService.approve(flowId, opinion));
    }

    /** 当前处理人退回给发起人 */
    @PostMapping("/{flowId}/return")
    @RequirePermission({"approval:operate"})
    public ApiResponse<ApprovalFlowView> returnToApplicant(@PathVariable Long flowId,
                                                          @RequestBody(required = false) OpinionRequest request) {
        String opinion = request == null ? null : request.getOpinion();
        return ApiResponse.ok(approvalApplicationService.returnToApplicant(flowId, opinion));
    }

    /** 当前处理人拒绝并结束 */
    @PostMapping("/{flowId}/reject")
    @RequirePermission({"approval:operate"})
    public ApiResponse<ApprovalFlowView> reject(@PathVariable Long flowId,
                                               @RequestBody(required = false) OpinionRequest request) {
        String opinion = request == null ? null : request.getOpinion();
        return ApiResponse.ok(approvalApplicationService.reject(flowId, opinion));
    }

    /** 当前处理人提交下一手 */
    @PostMapping("/{flowId}/submit-next")
    @RequirePermission({"approval:operate"})
    public ApiResponse<ApprovalFlowView> submitNext(@PathVariable Long flowId,
                                                    @Valid @RequestBody SubmitNextRequest request) {
        return ApiResponse.ok(approvalApplicationService.submitNext(
                flowId, request.getNextHandlerId(), request.getOpinion()));
    }

    /** 流程详情。仅发起人、当前处理人、流水中出现过的人、超级管理员可看 */
    @GetMapping("/{flowId}")
    @RequirePermission({"approval:todo"})
    public ApiResponse<ApprovalFlowView> detail(@PathVariable Long flowId) {
        return ApiResponse.ok(approvalApplicationService.getFlow(flowId));
    }

    /** 按业务单据查最新一条流程。查看范围同流程详情 */
    @GetMapping("/by-biz")
    @RequirePermission({"approval:todo"})
    public ApiResponse<ApprovalFlowView> byBiz(@RequestParam String bizType,
                                               @RequestParam String bizId) {
        return ApiResponse.ok(approvalApplicationService.getFlowByBiz(bizType, bizId));
    }

    /** 操作流水。查看范围同流程详情 */
    @GetMapping("/{flowId}/records")
    @RequirePermission({"approval:todo"})
    public ApiResponse<List<ApprovalRecordView>> records(@PathVariable Long flowId) {
        return ApiResponse.ok(approvalApplicationService.listRecords(flowId));
    }

    /** 当前用户待办（移动端） */
    @GetMapping("/todos/mine")
    @RequirePermission({"approval:todo"})
    public ApiResponse<PageResponse<ApprovalTodoView>> myTodos(
            @RequestParam(required = false) String status,
            @Valid PageRequest pageRequest) {
        return ApiResponse.ok(approvalApplicationService.pageMyTodos(
                status, pageRequest.getPageNo(), pageRequest.getPageSize()));
    }

    public static class SubmitRequest {
        @NotBlank
        private String bizType;
        @NotBlank
        private String bizId;
        @NotBlank
        private String title;
        @NotNull
        private Long firstHandlerId;
        private String opinion;

        public String getBizType() { return bizType; }
        public void setBizType(String bizType) { this.bizType = bizType; }
        public String getBizId() { return bizId; }
        public void setBizId(String bizId) { this.bizId = bizId; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public Long getFirstHandlerId() { return firstHandlerId; }
        public void setFirstHandlerId(Long firstHandlerId) { this.firstHandlerId = firstHandlerId; }
        public String getOpinion() { return opinion; }
        public void setOpinion(String opinion) { this.opinion = opinion; }
    }

    public static class OpinionRequest {
        private String opinion;
        public String getOpinion() { return opinion; }
        public void setOpinion(String opinion) { this.opinion = opinion; }
    }

    public static class SubmitNextRequest {
        @NotNull
        private Long nextHandlerId;
        private String opinion;

        public Long getNextHandlerId() { return nextHandlerId; }
        public void setNextHandlerId(Long nextHandlerId) { this.nextHandlerId = nextHandlerId; }
        public String getOpinion() { return opinion; }
        public void setOpinion(String opinion) { this.opinion = opinion; }
    }
}
