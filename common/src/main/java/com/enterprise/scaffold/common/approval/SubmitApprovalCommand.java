package com.enterprise.scaffold.common.approval;

/**
 * 提交 / 重新提交审批的入参。
 */
public class SubmitApprovalCommand {
    private String bizType;
    private String bizId;
    private String title;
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
