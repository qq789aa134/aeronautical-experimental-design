package com.aed.common.core.workflow.approvalworkflow;

/**
 * 统一审批回调接口。
 * workflow-service 在审批状态变化后把 {@link ApprovalActionEvent} 交给实现方；
 * 实现方可以是本进程内的通道发送器，也可以是业务服务消费后的落库处理器。
 */
public interface ApprovalCallback {

    /**
     * 处理一次审批动作。实现方应自行保证幂等，失败只记录日志、不向外抛出，避免拖垮审批主流程或消息消费。
     */
    void onApprovalAction(ApprovalActionEvent event);
}
