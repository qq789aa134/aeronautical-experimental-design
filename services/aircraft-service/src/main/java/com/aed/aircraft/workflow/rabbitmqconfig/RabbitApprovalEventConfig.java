package com.aed.aircraft.workflow.rabbitmqconfig;

import com.aed.common.core.workflow.rabbitmqconfig.ApprovalActionRabbitConstants;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 审批事件 RabbitMQ 拓扑声明（与 workflow-service 侧声明一致，幂等）：
 * 交换机、队列与绑定。broker 未就绪时连接恢复后自动补建，不影响应用启动。
 */
@Configuration
public class RabbitApprovalEventConfig {

    /**
     * 审批动作事件 topic 交换机。
     */
    @Bean
    public TopicExchange approvalActionExchange() {
        return new TopicExchange(ApprovalActionRabbitConstants.EXCHANGE, true, false);
    }

    /**
     * 审批动作事件队列（持久化）。
     */
    @Bean
    public Queue approvalActionQueue() {
        return new Queue(ApprovalActionRabbitConstants.QUEUE, true);
    }

    /**
     * 队列绑定到交换机，路由键见 {@link ApprovalActionRabbitConstants#ROUTING_KEY}。
     */
    @Bean
    public Binding approvalActionBinding(@Qualifier("approvalActionQueue") Queue approvalActionQueue,
                                         @Qualifier("approvalActionExchange") TopicExchange approvalActionExchange) {
        return BindingBuilder.bind(approvalActionQueue)
                .to(approvalActionExchange)
                .with(ApprovalActionRabbitConstants.ROUTING_KEY);
    }
}
