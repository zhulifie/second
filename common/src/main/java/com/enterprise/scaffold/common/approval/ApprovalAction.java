package com.enterprise.scaffold.common.approval;

/**
 * 审批操作动作。
 */
public enum ApprovalAction {
    SUBMIT("提交"),
    WITHDRAW("撤回"),
    APPROVE("审批通过"),
    RETURN("退回"),
    REJECT("拒绝"),
    SUBMIT_NEXT("提交下一手");

    private final String label;

    ApprovalAction(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static ApprovalAction fromCode(String code) {
        if (code == null) {
            throw new IllegalArgumentException("审批动作不能为空");
        }
        return ApprovalAction.valueOf(code);
    }
}
