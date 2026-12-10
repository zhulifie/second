package com.enterprise.scaffold.common.approval;

import java.time.LocalDateTime;

public class ApprovalRecordView {
    private Long id;
    private Long flowId;
    private String action;
    private String actionLabel;
    private Long operatorId;
    private Long fromUserId;
    private Long toUserId;
    private String opinion;
    private LocalDateTime createdTime;

    public static ApprovalRecordView from(ApprovalRecordDO record) {
        if (record == null) {
            return null;
        }
        ApprovalRecordView view = new ApprovalRecordView();
        view.setId(record.getId());
        view.setFlowId(record.getFlowId());
        view.setAction(record.getAction());
        view.setActionLabel(ApprovalAction.fromCode(record.getAction()).getLabel());
        view.setOperatorId(record.getOperatorId());
        view.setFromUserId(record.getFromUserId());
        view.setToUserId(record.getToUserId());
        view.setOpinion(record.getOpinion());
        view.setCreatedTime(record.getCreatedTime());
        return view;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFlowId() { return flowId; }
    public void setFlowId(Long flowId) { this.flowId = flowId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getActionLabel() { return actionLabel; }
    public void setActionLabel(String actionLabel) { this.actionLabel = actionLabel; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public Long getFromUserId() { return fromUserId; }
    public void setFromUserId(Long fromUserId) { this.fromUserId = fromUserId; }
    public Long getToUserId() { return toUserId; }
    public void setToUserId(Long toUserId) { this.toUserId = toUserId; }
    public String getOpinion() { return opinion; }
    public void setOpinion(String opinion) { this.opinion = opinion; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
}
