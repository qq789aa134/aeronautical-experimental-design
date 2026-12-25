package com.aed.workflow.service.rabbitmqconfig;

import com.aed.common.core.workflow.rabbitmqconfig.WorkflowStartRabbitConstants;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 启动流程命令 RabbitMQ 拓扑声明：交换机、队列与绑定。
 * 声明是幂等的，broker 未就绪时连接恢复后自动补建，不影响应用启动。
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
