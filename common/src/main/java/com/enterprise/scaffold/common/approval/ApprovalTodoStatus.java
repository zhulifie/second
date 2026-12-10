package com.enterprise.scaffold.common.approval;

/**
 * 审批待办状态。
 * DONE：当前处理人自己完成（审批通过、提交下一手、退回、发起人重新提交时关闭自己的退回待办）。
 * CANCELLED：被连带关闭（撤回、拒绝时关闭未完成待办）。
 */
public enum ApprovalTodoStatus {
    PENDING("待处理"),
    DONE("已处理"),
    CANCELLED("已取消");

    private final String label;

    ApprovalTodoStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static ApprovalTodoStatus fromCode(String code) {
        if (code == null) {
            throw new IllegalArgumentException("待办状态不能为空");
        }
        return ApprovalTodoStatus.valueOf(code);
    }
}
