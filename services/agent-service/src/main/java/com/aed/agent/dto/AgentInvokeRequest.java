package com.aed.agent.dto;

/**
 * 智能体调用请求参数。
 * 对外接口使用 camelCase（与平台前端约定一致），转发给 Python Agent 时转换为 snake_case。
 *
 * @param userId    用户 ID（透传给 Python Agent）
 * @param message   对话内容（必填）
 * @param sessionId 会话 ID（透传给 Python Agent）
 */
public record AgentInvokeRequest(String userId, String message, String sessionId) {
}
