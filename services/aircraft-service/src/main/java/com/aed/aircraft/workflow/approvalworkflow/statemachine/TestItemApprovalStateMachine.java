package com.aed.aircraft.workflow.approvalworkflow.statemachine;

import com.aed.common.core.workflow.approvalworkflow.ApprovalAction;
import com.aed.common.core.workflow.approvalworkflow.WorkflowStatus;

/**
 * 试验项审批状态机：只迁移 {@code approval_status}，不改 {@code release_state}。
 * 发布接口仍直接把试验项置为已发布；审批回调按本状态机更新工作流状态。
 *
 * <p>合法迁移：
 * none/cancelled/rejected --发布--> pending；
 * pending --中间同意或拒绝--> pending；
 * pending --办结同意--> approved；
 * pending --办结拒绝--> rejected；
 * pending --强制结束--> cancelled；
 * 任意审批态 --撤回--> none。
 * 终态重复投递同一结果视为幂等，保持原状态。
 */
public final class TestItemApprovalStateMachine {

    private TestItemApprovalStateMachine() {
    }

    /**
     * 发布成功后进入审批中。已是 pending 时保持不变（重复发布由发布接口本身拒绝）。
     */
    public static WorkflowStatus afterRelease(String currentApprovalStatus) {
        WorkflowStatus current = requireKnown(currentApprovalStatus);
        if (current == WorkflowStatus.PENDING) {
            return WorkflowStatus.PENDING;
        }
        if (current == WorkflowStatus.NONE
                || current == WorkflowStatus.CANCELLED
                || current == WorkflowStatus.REJECTED
                || current == WorkflowStatus.APPROVED) {
            return WorkflowStatus.PENDING;
        }
        throw new IllegalArgumentException("试验项审批状态不允许发起流程：" + current.code());
    }

    /**
     * 撤回后回到未进入审批。
     */
    public static WorkflowStatus afterRecall() {
        return WorkflowStatus.NONE;
    }

    /**
     * 按审批动作计算下一状态。非法迁移抛出 {@link IllegalArgumentException}。
     */
    public static WorkflowStatus transit(String currentApprovalStatus, ApprovalAction action, boolean processFinished) {
        if (action == null) {
            throw new IllegalArgumentException("审批动作不能为空");
        }
        WorkflowStatus current = requireKnown(currentApprovalStatus);
        WorkflowStatus target = WorkflowStatus.fromAction(action, processFinished);
        if (current == target) {
            return current;
        }
        if (current == WorkflowStatus.PENDING) {
            if (target == WorkflowStatus.PENDING
                    || target == WorkflowStatus.APPROVED
                    || target == WorkflowStatus.REJECTED
                    || target == WorkflowStatus.CANCELLED) {
                return target;
            }
        }
        // 兼容：流程由 HTTP 直接开启、业务侧尚未写成 pending 时，允许从 none 落到审批结果
        if (current == WorkflowStatus.NONE
                && (target == WorkflowStatus.PENDING
                || target == WorkflowStatus.APPROVED
                || target == WorkflowStatus.REJECTED
                || target == WorkflowStatus.CANCELLED)) {
            return target;
        }
        throw new IllegalArgumentException(
                "试验项审批状态不允许从 " + current.code() + " 迁移到 " + target.code());
    }

    /**
     * 空值按 none 处理；无法识别的编码视为非法状态。
     */
    public static WorkflowStatus requireKnown(String currentApprovalStatus) {
        WorkflowStatus current = WorkflowStatus.fromCode(currentApprovalStatus);
        if (current == null) {
            throw new IllegalArgumentException("试验项审批状态非法：" + currentApprovalStatus);
        }
        return current;
    }
}
