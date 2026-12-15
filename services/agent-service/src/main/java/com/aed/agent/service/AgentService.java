package com.aed.agent.service;

import com.aed.agent.client.PythonAgentClient;
import com.aed.agent.dto.AgentInvokeRequest;
import com.aed.agent.dto.AgentInvokeResponse;
import org.springframework.stereotype.Service;

/**
 * 智能体业务服务：参数校验并调用 Python Agent。
 */
@Service
public class AgentService {

    private final PythonAgentClient pythonAgentClient;

    public AgentService(PythonAgentClient pythonAgentClient) {
        this.pythonAgentClient = pythonAgentClient;
    }

    /**
     * 调用 Python Agent 进行对话。
     *
     * @param request 对话请求（message 必填；userId/sessionId 透传，Python 侧决定是否必填）
     * @return Agent 回复
     */
    public AgentInvokeResponse invoke(AgentInvokeRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new IllegalArgumentException("message 不能为空");
        }
        return pythonAgentClient.invoke(request);
    }
}
