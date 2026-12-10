package com.enterprise.scaffold.common.approval;

import java.time.LocalDateTime;

public class ApprovalTodoView {
    private Long id;
    private Long flowId;
    private Long assigneeId;
    private String title;
    private String status;
    private String statusLabel;
    private String bizType;
    private String bizId;
    private String flowStatus;
    private Long applicantId;
    private Long currentHandlerId;
    private LocalDateTime createdTime;
    private LocalDateTime finishedTime;

    public static ApprovalTodoView from(ApprovalTodoDO todo) {
        if (todo == null) {
            return null;
        }
        ApprovalTodoView view = new ApprovalTodoView();
        view.setId(todo.getId());
        view.setFlowId(todo.getFlowId());
        view.setAssigneeId(todo.getAssigneeId());
        view.setTitle(todo.getTitle());
        view.setStatus(todo.getStatus());
        view.setStatusLabel(ApprovalTodoStatus.fromCode(todo.getStatus()).getLabel());
        view.setCreatedTime(todo.getCreatedTime());
        view.setFinishedTime(todo.getFinishedTime());
        return view;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFlowId() { return flowId; }
    public void setFlowId(Long flowId) { this.flowId = flowId; }
    public Long getAssigneeId() { return assigneeId; }
    public void setAssigneeId(Long assigneeId) { this.assigneeId = assigneeId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getStatusLabel() { return statusLabel; }
    public void setStatusLabel(String statusLabel) { this.statusLabel = statusLabel; }
    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }
    public String getBizId() { return bizId; }
    public void setBizId(String bizId) { this.bizId = bizId; }
    public String getFlowStatus() { return flowStatus; }
    public void setFlowStatus(String flowStatus) { this.flowStatus = flowStatus; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public Long getCurrentHandlerId() { return currentHandlerId; }
    public void setCurrentHandlerId(Long currentHandlerId) { this.currentHandlerId = currentHandlerId; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public LocalDateTime getFinishedTime() { return finishedTime; }
    public void setFinishedTime(LocalDateTime finishedTime) { this.finishedTime = finishedTime; }
}
