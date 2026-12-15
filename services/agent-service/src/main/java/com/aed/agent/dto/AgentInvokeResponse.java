package com.aed.agent.dto;

/**
 * 智能体调用结果：与 Python Agent 返回体一致。
 *
 * @param reply  Agent 回复内容
 * @param status 调用状态（success 表示成功）
 */
public record AgentInvokeResponse(String reply, String status) {
}
