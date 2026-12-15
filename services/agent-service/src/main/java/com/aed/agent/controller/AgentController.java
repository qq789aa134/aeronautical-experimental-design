package com.aed.agent.controller;

import com.aed.agent.dto.AgentInvokeRequest;
import com.aed.agent.dto.AgentInvokeResponse;
import com.aed.agent.service.AgentService;
import com.aed.common.web.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 智能体接口：转发调用外部 Python Agent 服务。
 * 类级路径 /api/v1/agent/Agent（第三段模块接口名 agent，第四段类接口名 Agent）。
 */
@RestController
@RequestMapping("/api/v1/agent/Agent")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    /**
     * 调用 Python Agent 对话（agent:invoke）。
     * 参数校验失败与 Python 服务异常均以 HTTP 200 + success=false 返回，与平台统一返回格式一致。
     *
     * @param request 对话请求（userId、message、sessionId）
     * @return Agent 回复
     */
    @PreAuthorize("hasAuthority('agent:invoke')")
    @PostMapping("/invoke")
    public ApiResponse<AgentInvokeResponse> invoke(@RequestBody AgentInvokeRequest request) {
        try {
            return ApiResponse.ok(agentService.invoke(request));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }
}
