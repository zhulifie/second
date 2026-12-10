-- 第二版：公共审批流（仅业务库 admin_biz）

CREATE TABLE approval_flow (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    biz_type            VARCHAR(64)  NOT NULL COMMENT '业务类型',
    biz_id              VARCHAR(64)  NOT NULL COMMENT '业务单据 ID',
    title               VARCHAR(255) NOT NULL COMMENT '流程标题',
    applicant_id        BIGINT       NOT NULL COMMENT '发起人用户 ID',
    current_handler_id  BIGINT       NOT NULL COMMENT '当前处理人用户 ID',
    status              VARCHAR(32)  NOT NULL COMMENT 'APPROVING/RETURNED/WITHDRAWN/REJECTED/APPROVED',
    version             INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_time        DATETIME     NOT NULL,
    updated_time        DATETIME     NOT NULL,
    PRIMARY KEY (id),
    KEY idx_approval_flow_biz (biz_type, biz_id),
    KEY idx_approval_flow_handler_status (current_handler_id, status),
    KEY idx_approval_flow_applicant (applicant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批流程实例';

CREATE TABLE approval_record (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    flow_id       BIGINT       NOT NULL COMMENT '流程 ID',
    action        VARCHAR(32)  NOT NULL COMMENT 'SUBMIT/WITHDRAW/APPROVE/RETURN/REJECT/SUBMIT_NEXT',
    operator_id   BIGINT       NOT NULL COMMENT '操作人',
    from_user_id  BIGINT                DEFAULT NULL COMMENT '操作前处理人',
    to_user_id    BIGINT                DEFAULT NULL COMMENT '操作后处理人',
    opinion       VARCHAR(1000)         DEFAULT NULL COMMENT '意见',
    created_time  DATETIME     NOT NULL,
    PRIMARY KEY (id),
    KEY idx_approval_record_flow (flow_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批操作流水';

CREATE TABLE approval_todo (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    flow_id        BIGINT       NOT NULL COMMENT '流程 ID',
    assignee_id    BIGINT       NOT NULL COMMENT '待办人',
    title          VARCHAR(255) NOT NULL COMMENT '待办标题',
    status         VARCHAR(32)  NOT NULL COMMENT 'PENDING/DONE/CANCELLED',
    created_time   DATETIME     NOT NULL,
    finished_time  DATETIME              DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_approval_todo_assignee_status (assignee_id, status, id),
    KEY idx_approval_todo_flow (flow_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='本系统移动端审批待办';
