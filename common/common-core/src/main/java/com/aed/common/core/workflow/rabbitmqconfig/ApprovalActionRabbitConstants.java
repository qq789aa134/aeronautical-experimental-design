package com.aed.common.core.workflow.rabbitmqconfig;

import com.aed.common.core.workflow.approvalworkflow.ApprovalActionEvent;

/**
 * 审批动作事件 RabbitMQ 通道常量，发送方与消费方共用。
 * 审批回调以本通道把 {@link ApprovalActionEvent} 投递给业务服务。
 * 消息体为事件 JSON 字符串，消费方按业务状态幂等去重。
 */
public final class ApprovalActionRabbitConstants {

    /** 审批动作事件交换机（topic 类型） */
    public static final String EXCHANGE = "approval-action-exchange";

    /** 审批动作事件队列 */
    public static final String QUEUE = "approval-action-queue";

    /** 路由键：所有审批动作事件统一走该键 */
    public static final String ROUTING_KEY = "approval-action";

    private ApprovalActionRabbitConstants() {
    }
}
