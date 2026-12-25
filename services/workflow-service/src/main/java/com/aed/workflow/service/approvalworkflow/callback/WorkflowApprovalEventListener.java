package com.aed.workflow.service.approvalworkflow.callback;

import com.aed.common.core.workflow.approvalworkflow.ApprovalActionEvent;
import com.aed.common.core.workflow.approvalworkflow.ApprovalCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * 审批动作事件发送：在 agree/reject/end 事务提交后，把统一的 {@link ApprovalActionEvent}
 * 交给全部 {@link ApprovalCallback} 实现。当前投递通道是 RabbitMQ。
 * 回调失败只记日志不抛出：事务已提交无法回滚，AFTER_COMMIT 回调抛异常会以 500 冒到 HTTP 调用方，审批不能被消息队列拖垮。
 */
@Component
public class WorkflowApprovalEventListener {

    private static final Logger log = LoggerFactory.getLogger(WorkflowApprovalEventListener.class);

    private final List<ApprovalCallback> callbacks;

    public WorkflowApprovalEventListener(List<ApprovalCallback> callbacks) {
        this.callbacks = callbacks;
    }

    /**
     * 事务提交后把审批动作扇出到全部回调实现。各通道相互独立，互不影响。
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onApprovalAction(ApprovalActionEvent event) {
        for (ApprovalCallback callback : callbacks) {
            try {
                callback.onApprovalAction(event);
            } catch (Exception ex) {
                log.error("审批回调执行失败 callback={} instanceId={} action={}",
                        callback.getClass().getSimpleName(), event.instanceId(), event.action(), ex);
            }
        }
    }
}
