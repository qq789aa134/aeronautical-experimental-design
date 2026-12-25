package com.aed.common.core.workflow.rabbitmqconfig;

/**
 * 启动流程命令的 RabbitMQ 通道常量，发送方（aircraft-service）与消费方（workflow-service）共用。
 */
public final class WorkflowStartRabbitConstants {

    /** 启动流程命令交换机（topic 类型） */
    public static final String EXCHANGE = "workflow-start-exchange";

    /** 启动流程命令队列 */
    public static final String QUEUE = "workflow-start-queue";

    /** 路由键：试验项发布后启动审批流程 */
    public static final String ROUTING_KEY = "workflow-start";

    private WorkflowStartRabbitConstants() {
    }
}
