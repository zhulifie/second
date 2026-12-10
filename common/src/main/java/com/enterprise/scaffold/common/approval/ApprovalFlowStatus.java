package com.enterprise.scaffold.common.approval;

/**
 * 审批流程状态。
 */
public enum ApprovalFlowStatus {
    APPROVING("审批中"),
    RETURNED("已退回"),
    WITHDRAWN("已撤回"),
    REJECTED("已拒绝"),
    APPROVED("已通过");

    private final String label;

    ApprovalFlowStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isTerminal() {
        return this == WITHDRAWN || this == REJECTED || this == APPROVED;
    }

    public boolean isOpen() {
        return this == APPROVING || this == RETURNED;
    }

    public static ApprovalFlowStatus fromCode(String code) {
        if (code == null) {
            throw new IllegalArgumentException("审批状态不能为空");
        }
        return ApprovalFlowStatus.valueOf(code);
    }
}
