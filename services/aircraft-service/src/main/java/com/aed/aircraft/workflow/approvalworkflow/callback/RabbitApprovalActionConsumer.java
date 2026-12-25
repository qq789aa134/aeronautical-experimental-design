package com.aed.aircraft.workflow.approvalworkflow.callback;

import com.aed.common.core.workflow.rabbitmqconfig.ApprovalActionRabbitConstants;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 通用审批动作事件 RabbitMQ 通道消费：消息体为 JSON 字符串，
 * 委托 {@link ApprovalActionHandler} 统一处理。重复投递由业务状态幂等去重。
 */
@Component
public class RabbitApprovalActionConsumer {

    private final ApprovalActionHandler handler;

    public RabbitApprovalActionConsumer(ApprovalActionHandler handler) {
        this.handler = handler;
    }

    /**
     * 监听审批动作事件队列（拓扑声明见 {@code rabbitmqconfig.RabbitApprovalEventConfig}）。
     */
    @RabbitListener(queues = ApprovalActionRabbitConstants.QUEUE)
    public void onApprovalAction(String message) {
        handler.handleJson(message);
    }
}
