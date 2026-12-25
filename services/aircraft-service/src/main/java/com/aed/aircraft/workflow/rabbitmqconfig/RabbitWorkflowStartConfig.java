package com.aed.aircraft.workflow.rabbitmqconfig;

import com.aed.common.core.workflow.rabbitmqconfig.WorkflowStartRabbitConstants;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 启动流程命令 RabbitMQ 拓扑声明（与 workflow-service 侧声明一致，幂等）。
 * aircraft-service 只负责投递，队列由两侧同时声明，避免消费端尚未启动时消息无处可落。
 */
@Configuration
public class RabbitWorkflowStartConfig {

    /**
     * 启动流程命令 topic 交换机。
     */
    @Bean
    public TopicExchange workflowStartExchange() {
        return new TopicExchange(WorkflowStartRabbitConstants.EXCHANGE, true, false);
    }

    /**
     * 启动流程命令队列（持久化）。
     */
    @Bean
    public Queue workflowStartQueue() {
        return new Queue(WorkflowStartRabbitConstants.QUEUE, true);
    }

    /**
     * 队列绑定到交换机，路由键见 {@link WorkflowStartRabbitConstants#ROUTING_KEY}。
     */
    @Bean
    public Binding workflowStartBinding(@Qualifier("workflowStartQueue") Queue workflowStartQueue,
                                        @Qualifier("workflowStartExchange") TopicExchange workflowStartExchange) {
        return BindingBuilder.bind(workflowStartQueue)
                .to(workflowStartExchange)
                .with(WorkflowStartRabbitConstants.ROUTING_KEY);
    }
}
