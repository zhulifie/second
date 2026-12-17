package com.enterprise.scaffold.common.approval;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.api.PageResponse;
import com.enterprise.scaffold.common.approval.mapper.ApprovalFlowMapper;
import com.enterprise.scaffold.common.approval.mapper.ApprovalRecordMapper;
import com.enterprise.scaffold.common.approval.mapper.ApprovalTodoMapper;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.UserContext;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ApprovalFlowServiceImpl implements ApprovalFlowService {
    private final ApprovalFlowMapper flowMapper;
    private final ApprovalRecordMapper recordMapper;
    private final ApprovalTodoMapper todoMapper;

    /** V3 迁移创建的唯一索引：同一 biz_type + biz_id 最多一条未结束流程 */
    static final String OPEN_BIZ_UNIQUE_INDEX = "uk_approval_flow_open_biz";
    static final String OPEN_FLOW_CONFLICT_MESSAGE = "该业务单据已有审批中的流程，不能重复提交";

    public ApprovalFlowServiceImpl(ApprovalFlowMapper flowMapper,
                                   ApprovalRecordMapper recordMapper,
                                   ApprovalTodoMapper todoMapper) {
        this.flowMapper = flowMapper;
        this.recordMapper = recordMapper;
        this.todoMapper = todoMapper;
    }

    @Override
    @Transactional
    public ApprovalFlowView submit(SubmitApprovalCommand command) {
        LoginUser user = UserContext.require();
        validateSubmitCommand(command);
        Long operatorId = user.getUserId();
        Long firstHandlerId = command.getFirstHandlerId();
        if (firstHandlerId.equals(operatorId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "第一手处理人不能是发起人自己");
        }

        ApprovalFlowDO open = findOpenFlow(command.getBizType(), command.getBizId());
        LocalDateTime now = LocalDateTime.now();

        if (open != null) {
            ApprovalFlowStatus status = ApprovalFlowStatus.fromCode(open.getStatus());
            if (status == ApprovalFlowStatus.APPROVING) {
                throw new BizException(ErrorCode.CONFLICT, OPEN_FLOW_CONFLICT_MESSAGE);
            }
            if (status == ApprovalFlowStatus.RETURNED) {
                if (!operatorId.equals(open.getApplicantId())) {
                    throw new BizException(ErrorCode.FORBIDDEN, "只有发起人才能在退回后重新提交");
                }
                Long fromUserId = open.getCurrentHandlerId();
                finishPendingTodos(open.getId(), operatorId, ApprovalTodoStatus.DONE, now);
                open.setTitle(StringUtils.hasText(command.getTitle()) ? command.getTitle().trim() : open.getTitle());
                open.setCurrentHandlerId(firstHandlerId);
                open.setStatus(ApprovalFlowStatus.APPROVING.name());
                open.setUpdatedTime(now);
                updateFlowOptimistic(open);

                insertRecord(open.getId(), ApprovalAction.SUBMIT, operatorId, fromUserId, firstHandlerId,
                        command.getOpinion(), now);
                createTodo(open.getId(), firstHandlerId, open.getTitle(), now);
                return ApprovalFlowView.from(open);
            }
            throw new BizException(ErrorCode.CONFLICT, "该业务单据存在未结束的审批流程");
        }

        ApprovalFlowDO flow = new ApprovalFlowDO();
        flow.setBizType(command.getBizType().trim());
        flow.setBizId(command.getBizId().trim());
        flow.setTitle(command.getTitle().trim());
        flow.setApplicantId(operatorId);
        flow.setCurrentHandlerId(firstHandlerId);
        flow.setStatus(ApprovalFlowStatus.APPROVING.name());
        flow.setVersion(0);
        flow.setCreatedTime(now);
        flow.setUpdatedTime(now);
        try {
            flowMapper.insert(flow);
        } catch (RuntimeException ex) {
            if (isOpenBizUniqueViolation(ex)) {
                // 并发兜底：两个请求同时通过上面的检查时，由唯一索引 uk_approval_flow_open_biz 拦住后插入的一条
                throw new BizException(ErrorCode.CONFLICT, OPEN_FLOW_CONFLICT_MESSAGE);
            }
            throw ex;
        }

        insertRecord(flow.getId(), ApprovalAction.SUBMIT, operatorId, operatorId, firstHandlerId,
                command.getOpinion(), now);
        createTodo(flow.getId(), firstHandlerId, flow.getTitle(), now);
        return ApprovalFlowView.from(flow);
    }

    @Override
    @Transactional
    public ApprovalFlowView withdraw(Long flowId, String opinion) {
        LoginUser user = UserContext.require();
        ApprovalFlowDO flow = requireFlow(flowId);
        requireApplicant(flow, user.getUserId());
        requireStatus(flow, ApprovalFlowStatus.APPROVING, "只有审批中的流程才能撤回");

        LocalDateTime now = LocalDateTime.now();
        Long fromUserId = flow.getCurrentHandlerId();
        cancelAllPendingTodos(flow.getId(), now);

        flow.setStatus(ApprovalFlowStatus.WITHDRAWN.name());
        flow.setUpdatedTime(now);
        updateFlowOptimistic(flow);

        insertRecord(flow.getId(), ApprovalAction.WITHDRAW, user.getUserId(), fromUserId, null, opinion, now);
        return ApprovalFlowView.from(flow);
    }

    @Override
    @Transactional
    public ApprovalFlowView approve(Long flowId, String opinion) {
        LoginUser user = UserContext.require();
        ApprovalFlowDO flow = requireFlow(flowId);
        requireNotApplicant(flow, user.getUserId());
        requireCurrentHandler(flow, user.getUserId());
        requireStatus(flow, ApprovalFlowStatus.APPROVING, "只有审批中的流程才能审批通过");

        LocalDateTime now = LocalDateTime.now();
        finishPendingTodos(flow.getId(), user.getUserId(), ApprovalTodoStatus.DONE, now);

        flow.setStatus(ApprovalFlowStatus.APPROVED.name());
        flow.setUpdatedTime(now);
        updateFlowOptimistic(flow);

        insertRecord(flow.getId(), ApprovalAction.APPROVE, user.getUserId(), user.getUserId(), null, opinion, now);
        return ApprovalFlowView.from(flow);
    }

    @Override
    @Transactional
    public ApprovalFlowView returnToApplicant(Long flowId, String opinion) {
        LoginUser user = UserContext.require();
        ApprovalFlowDO flow = requireFlow(flowId);
        requireNotApplicant(flow, user.getUserId());
        requireCurrentHandler(flow, user.getUserId());
        requireStatus(flow, ApprovalFlowStatus.APPROVING, "只有审批中的流程才能退回");

        LocalDateTime now = LocalDateTime.now();
        Long applicantId = flow.getApplicantId();
        finishPendingTodos(flow.getId(), user.getUserId(), ApprovalTodoStatus.DONE, now);

        flow.setStatus(ApprovalFlowStatus.RETURNED.name());
        flow.setCurrentHandlerId(applicantId);
        flow.setUpdatedTime(now);
        updateFlowOptimistic(flow);

        insertRecord(flow.getId(), ApprovalAction.RETURN, user.getUserId(), user.getUserId(), applicantId, opinion, now);
        createTodo(flow.getId(), applicantId, flow.getTitle() + "（已退回，请修改后重新提交）", now);
        return ApprovalFlowView.from(flow);
    }

    @Override
    @Transactional
    public ApprovalFlowView reject(Long flowId, String opinion) {
        LoginUser user = UserContext.require();
        ApprovalFlowDO flow = requireFlow(flowId);
        requireNotApplicant(flow, user.getUserId());
        requireCurrentHandler(flow, user.getUserId());
        requireStatus(flow, ApprovalFlowStatus.APPROVING, "只有审批中的流程才能拒绝");

        LocalDateTime now = LocalDateTime.now();
        // 拒绝：当前处理人完成自己的动作用 DONE；若仍有其他人的 PENDING 则 CANCELLED
        finishPendingTodos(flow.getId(), user.getUserId(), ApprovalTodoStatus.DONE, now);
        cancelAllPendingTodos(flow.getId(), now);

        flow.setStatus(ApprovalFlowStatus.REJECTED.name());
        flow.setUpdatedTime(now);
        updateFlowOptimistic(flow);

        insertRecord(flow.getId(), ApprovalAction.REJECT, user.getUserId(), user.getUserId(), null, opinion, now);
        return ApprovalFlowView.from(flow);
    }

    @Override
    @Transactional
    public ApprovalFlowView submitNext(Long flowId, Long nextHandlerId, String opinion) {
        LoginUser user = UserContext.require();
        if (nextHandlerId == null || nextHandlerId.longValue() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "必须指定下一手处理人");
        }
        ApprovalFlowDO flow = requireFlow(flowId);
        requireNotApplicant(flow, user.getUserId());
        requireCurrentHandler(flow, user.getUserId());
        requireStatus(flow, ApprovalFlowStatus.APPROVING, "只有审批中的流程才能提交下一手");
        if (nextHandlerId.equals(user.getUserId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "下一手处理人不能是自己");
        }
        if (nextHandlerId.equals(flow.getApplicantId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "下一手处理人不能是发起人，发起人不能审批自己的申请");
        }

        LocalDateTime now = LocalDateTime.now();
        finishPendingTodos(flow.getId(), user.getUserId(), ApprovalTodoStatus.DONE, now);

        flow.setCurrentHandlerId(nextHandlerId);
        flow.setUpdatedTime(now);
        updateFlowOptimistic(flow);

        insertRecord(flow.getId(), ApprovalAction.SUBMIT_NEXT, user.getUserId(), user.getUserId(), nextHandlerId,
                opinion, now);
        createTodo(flow.getId(), nextHandlerId, flow.getTitle(), now);
        return ApprovalFlowView.from(flow);
    }

    @Override
    public ApprovalFlowView getFlow(Long flowId) {
        ApprovalFlowDO flow = requireFlow(flowId);
        requireViewPermission(flow);
        return ApprovalFlowView.from(flow);
    }

    @Override
    public ApprovalFlowView getFlowByBiz(String bizType, String bizId) {
        if (!StringUtils.hasText(bizType) || !StringUtils.hasText(bizId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "bizType 与 bizId 不能为空");
        }
        LambdaQueryWrapper<ApprovalFlowDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApprovalFlowDO::getBizType, bizType.trim())
                .eq(ApprovalFlowDO::getBizId, bizId.trim())
                .orderByDesc(ApprovalFlowDO::getId)
                .last("LIMIT 1");
        ApprovalFlowDO flow = flowMapper.selectOne(wrapper);
        if (flow == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "审批流程不存在");
        }
        requireViewPermission(flow);
        return ApprovalFlowView.from(flow);
    }

    @Override
    public List<ApprovalRecordView> listRecords(Long flowId) {
        ApprovalFlowDO flow = requireFlow(flowId);
        requireViewPermission(flow);
        LambdaQueryWrapper<ApprovalRecordDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApprovalRecordDO::getFlowId, flowId)
                .orderByAsc(ApprovalRecordDO::getId);
        List<ApprovalRecordDO> rows = recordMapper.selectList(wrapper);
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        List<ApprovalRecordView> result = new ArrayList<ApprovalRecordView>(rows.size());
        for (ApprovalRecordDO row : rows) {
            result.add(ApprovalRecordView.from(row));
        }
        return result;
    }

    @Override
    public PageResponse<ApprovalTodoView> pageMyTodos(String status, int pageNo, int pageSize) {
        LoginUser user = UserContext.require();
        int safePageNo = pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize < 1 ? 10 : Math.min(pageSize, 200);

        LambdaQueryWrapper<ApprovalTodoDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApprovalTodoDO::getAssigneeId, user.getUserId());
        if (StringUtils.hasText(status)) {
            ApprovalTodoStatus.fromCode(status.trim());
            wrapper.eq(ApprovalTodoDO::getStatus, status.trim());
        }
        wrapper.orderByDesc(ApprovalTodoDO::getId);

        Page<ApprovalTodoDO> page = new Page<ApprovalTodoDO>(safePageNo, safePageSize);
        Page<ApprovalTodoDO> result = todoMapper.selectPage(page, wrapper);
        List<ApprovalTodoDO> records = result.getRecords();
        if (records == null || records.isEmpty()) {
            return PageResponse.of(result.getTotal(), safePageNo, safePageSize, Collections.<ApprovalTodoView>emptyList());
        }

        List<Long> flowIds = new ArrayList<Long>();
        for (ApprovalTodoDO todo : records) {
            if (todo.getFlowId() != null && !flowIds.contains(todo.getFlowId())) {
                flowIds.add(todo.getFlowId());
            }
        }
        Map<Long, ApprovalFlowDO> flowMap = loadFlows(flowIds);

        List<ApprovalTodoView> views = new ArrayList<ApprovalTodoView>(records.size());
        for (ApprovalTodoDO todo : records) {
            ApprovalTodoView view = ApprovalTodoView.from(todo);
            ApprovalFlowDO flow = flowMap.get(todo.getFlowId());
            if (flow != null) {
                view.setBizType(flow.getBizType());
                view.setBizId(flow.getBizId());
                view.setFlowStatus(flow.getStatus());
                view.setApplicantId(flow.getApplicantId());
                view.setCurrentHandlerId(flow.getCurrentHandlerId());
            }
            views.add(view);
        }
        return PageResponse.of(result.getTotal(), safePageNo, safePageSize, views);
    }

    private Map<Long, ApprovalFlowDO> loadFlows(List<Long> flowIds) {
        if (flowIds == null || flowIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<ApprovalFlowDO> flows = flowMapper.selectBatchIds(flowIds);
        Map<Long, ApprovalFlowDO> map = new HashMap<Long, ApprovalFlowDO>();
        if (flows != null) {
            for (ApprovalFlowDO flow : flows) {
                map.put(flow.getId(), flow);
            }
        }
        return map;
    }

    private void validateSubmitCommand(SubmitApprovalCommand command) {
        if (command == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "提交参数不能为空");
        }
        if (!StringUtils.hasText(command.getBizType())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "bizType 不能为空");
        }
        if (!StringUtils.hasText(command.getBizId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "bizId 不能为空");
        }
        if (!StringUtils.hasText(command.getTitle())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "title 不能为空");
        }
        if (command.getFirstHandlerId() == null || command.getFirstHandlerId().longValue() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "必须指定第一手处理人");
        }
    }

    private ApprovalFlowDO findOpenFlow(String bizType, String bizId) {
        LambdaQueryWrapper<ApprovalFlowDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApprovalFlowDO::getBizType, bizType.trim())
                .eq(ApprovalFlowDO::getBizId, bizId.trim())
                .in(ApprovalFlowDO::getStatus, Arrays.asList(
                        ApprovalFlowStatus.APPROVING.name(),
                        ApprovalFlowStatus.RETURNED.name()))
                .orderByDesc(ApprovalFlowDO::getId);
        List<ApprovalFlowDO> list = flowMapper.selectList(wrapper);
        if (list == null || list.isEmpty()) {
            return null;
        }
        return list.get(0);
    }

    private ApprovalFlowDO requireFlow(Long flowId) {
        if (flowId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "flowId 不能为空");
        }
        ApprovalFlowDO flow = flowMapper.selectById(flowId);
        if (flow == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "审批流程不存在");
        }
        return flow;
    }

    /**
     * 查看流程详情 / 流水的水平权限：
     * 超级管理员、发起人、当前处理人，以及审批流水中出现过的人（operator_id / from_user_id / to_user_id）。
     */
    private void requireViewPermission(ApprovalFlowDO flow) {
        LoginUser user = UserContext.require();
        if (user.isSuperAdmin()) {
            return;
        }
        Long userId = user.getUserId();
        if (userId != null
                && (userId.equals(flow.getApplicantId()) || userId.equals(flow.getCurrentHandlerId()))) {
            return;
        }
        if (userId != null && appearsInRecords(flow.getId(), userId)) {
            return;
        }
        throw new BizException(ErrorCode.HORIZONTAL_FORBIDDEN, "无权查看该审批流程");
    }

    private boolean appearsInRecords(Long flowId, Long userId) {
        LambdaQueryWrapper<ApprovalRecordDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApprovalRecordDO::getFlowId, flowId)
                .and(w -> w.eq(ApprovalRecordDO::getOperatorId, userId)
                        .or().eq(ApprovalRecordDO::getFromUserId, userId)
                        .or().eq(ApprovalRecordDO::getToUserId, userId))
                .last("LIMIT 1");
        List<ApprovalRecordDO> rows = recordMapper.selectList(wrapper);
        if (rows == null) {
            return false;
        }
        // 不依赖 mock / 方言对 wrapper 的处理，这里再按 flowId 和人员过滤一次
        for (ApprovalRecordDO row : rows) {
            if (!flowId.equals(row.getFlowId())) {
                continue;
            }
            if (userId.equals(row.getOperatorId())
                    || userId.equals(row.getFromUserId())
                    || userId.equals(row.getToUserId())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断是否为「同一单据已有未结束流程」的唯一索引冲突（uk_approval_flow_open_biz）。
     */
    private boolean isOpenBizUniqueViolation(Throwable ex) {
        Throwable current = ex;
        for (int depth = 0; current != null && depth < 10; depth++) {
            String message = current.getMessage();
            if (message != null && message.contains(OPEN_BIZ_UNIQUE_INDEX)) {
                return true;
            }
            if (current.getCause() == current) {
                break;
            }
            current = current.getCause();
        }
        return false;
    }

    private void requireApplicant(ApprovalFlowDO flow, Long userId) {
        if (!userId.equals(flow.getApplicantId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只有发起人可以执行该操作");
        }
    }

    /**
     * 禁自批兜底：审批动作（通过 / 退回 / 拒绝 / 提交下一手）的操作人不能是发起人。
     * 即使历史数据已把当前处理人 / 待办转给了发起人，也在这里拦截。
     */
    private void requireNotApplicant(ApprovalFlowDO flow, Long userId) {
        if (userId != null && userId.equals(flow.getApplicantId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "发起人不能审批自己的申请");
        }
    }

    private void requireCurrentHandler(ApprovalFlowDO flow, Long userId) {
        if (!userId.equals(flow.getCurrentHandlerId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只有当前处理人可以执行该操作");
        }
    }

    private void requireStatus(ApprovalFlowDO flow, ApprovalFlowStatus expected, String message) {
        ApprovalFlowStatus status = ApprovalFlowStatus.fromCode(flow.getStatus());
        if (status != expected) {
            throw new BizException(ErrorCode.BAD_REQUEST, message);
        }
    }

    private void updateFlowOptimistic(ApprovalFlowDO flow) {
        Integer oldVersion = flow.getVersion() == null ? 0 : flow.getVersion();
        flow.setVersion(oldVersion + 1);
        LambdaQueryWrapper<ApprovalFlowDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApprovalFlowDO::getId, flow.getId())
                .eq(ApprovalFlowDO::getVersion, oldVersion);
        int rows = flowMapper.update(flow, wrapper);
        if (rows == 0) {
            throw new BizException(ErrorCode.CONFLICT, "审批流程已被他人处理，请刷新后重试");
        }
    }

    private void insertRecord(Long flowId, ApprovalAction action, Long operatorId,
                              Long fromUserId, Long toUserId, String opinion, LocalDateTime now) {
        ApprovalRecordDO record = new ApprovalRecordDO();
        record.setFlowId(flowId);
        record.setAction(action.name());
        record.setOperatorId(operatorId);
        record.setFromUserId(fromUserId);
        record.setToUserId(toUserId);
        record.setOpinion(opinion);
        record.setCreatedTime(now);
        recordMapper.insert(record);
    }

    private void createTodo(Long flowId, Long assigneeId, String title, LocalDateTime now) {
        ApprovalTodoDO todo = new ApprovalTodoDO();
        todo.setFlowId(flowId);
        todo.setAssigneeId(assigneeId);
        todo.setTitle(title);
        todo.setStatus(ApprovalTodoStatus.PENDING.name());
        todo.setCreatedTime(now);
        todoMapper.insert(todo);
    }

    private void finishPendingTodos(Long flowId, Long assigneeId, ApprovalTodoStatus target, LocalDateTime now) {
        LambdaQueryWrapper<ApprovalTodoDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApprovalTodoDO::getFlowId, flowId)
                .eq(ApprovalTodoDO::getAssigneeId, assigneeId)
                .eq(ApprovalTodoDO::getStatus, ApprovalTodoStatus.PENDING.name());
        List<ApprovalTodoDO> todos = todoMapper.selectList(wrapper);
        if (todos == null || todos.isEmpty()) {
            return;
        }
        for (ApprovalTodoDO todo : todos) {
            if (!assigneeId.equals(todo.getAssigneeId())) {
                continue;
            }
            todo.setStatus(target.name());
            todo.setFinishedTime(now);
            todoMapper.updateById(todo);
        }
    }

    private void cancelAllPendingTodos(Long flowId, LocalDateTime now) {
        LambdaQueryWrapper<ApprovalTodoDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApprovalTodoDO::getFlowId, flowId)
                .eq(ApprovalTodoDO::getStatus, ApprovalTodoStatus.PENDING.name());
        List<ApprovalTodoDO> todos = todoMapper.selectList(wrapper);
        if (todos == null || todos.isEmpty()) {
            return;
        }
        for (ApprovalTodoDO todo : todos) {
            todo.setStatus(ApprovalTodoStatus.CANCELLED.name());
            todo.setFinishedTime(now);
            todoMapper.updateById(todo);
        }
    }
}
