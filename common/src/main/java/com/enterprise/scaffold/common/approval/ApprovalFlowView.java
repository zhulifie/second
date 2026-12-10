package com.enterprise.scaffold.common.approval;

import java.time.LocalDateTime;

public class ApprovalFlowView {
    private Long id;
    private String bizType;
    private String bizId;
    private String title;
    private Long applicantId;
    private Long currentHandlerId;
    private String status;
    private String statusLabel;
    private Integer version;
    private LocalDateTime createdTime;
    private LocalDateTime updatedTime;

    public static ApprovalFlowView from(ApprovalFlowDO flow) {
        if (flow == null) {
            return null;
        }
        ApprovalFlowView view = new ApprovalFlowView();
        view.setId(flow.getId());
        view.setBizType(flow.getBizType());
        view.setBizId(flow.getBizId());
        view.setTitle(flow.getTitle());
        view.setApplicantId(flow.getApplicantId());
        view.setCurrentHandlerId(flow.getCurrentHandlerId());
        view.setStatus(flow.getStatus());
        ApprovalFlowStatus status = ApprovalFlowStatus.fromCode(flow.getStatus());
        view.setStatusLabel(status.getLabel());
        view.setVersion(flow.getVersion());
        view.setCreatedTime(flow.getCreatedTime());
        view.setUpdatedTime(flow.getUpdatedTime());
        return view;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }
    public String getBizId() { return bizId; }
    public void setBizId(String bizId) { this.bizId = bizId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public Long getCurrentHandlerId() { return currentHandlerId; }
    public void setCurrentHandlerId(Long currentHandlerId) { this.currentHandlerId = currentHandlerId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getStatusLabel() { return statusLabel; }
    public void setStatusLabel(String statusLabel) { this.statusLabel = statusLabel; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public LocalDateTime getUpdatedTime() { return updatedTime; }
    public void setUpdatedTime(LocalDateTime updatedTime) { this.updatedTime = updatedTime; }
}
