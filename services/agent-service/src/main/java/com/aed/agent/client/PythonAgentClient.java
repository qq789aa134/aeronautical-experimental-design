package com.aed.agent.client;

import com.aed.agent.dto.AgentInvokeRequest;
import com.aed.agent.dto.AgentInvokeResponse;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Python Agent 调用客户端：调用外部 Python Agent 服务（默认 http://127.0.0.1:9080）。
 * 失败统一包装为 IllegalStateException 抛出，由调用方转换为 ApiResponse.fail。
 */
@Component
public class PythonAgentClient {

    private static final Logger log = LoggerFactory.getLogger(PythonAgentClient.class);

    private final RestClient pythonRestClient;

    public PythonAgentClient(RestClient pythonRestClient) {
        this.pythonRestClient = pythonRestClient;
    }

    /**
     * 调用 Python Agent 对话接口（POST /api/v1/agent/invoke）。
     *
     * @param request 对话请求
     * @return Agent 回复
     */
    public AgentInvokeResponse invoke(AgentInvokeRequest request) {
        PythonInvokeRequest pythonRequest = new PythonInvokeRequest(
                request.userId(), request.message(), request.sessionId());
        try {
            AgentInvokeResponse response = pythonRestClient.post()
                    .uri("/api/v1/agent/invoke")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(pythonRequest)
                    .retrieve()
                    .body(AgentInvokeResponse.class);
            if (response == null || response.reply() == null) {
                throw new IllegalStateException("Python Agent 返回内容为空");
            }
            if (!"success".equals(response.status())) {
                throw new IllegalStateException("Python Agent 调用失败: status=" + response.status());
            }
            return response;
        } catch (RestClientResponseException ex) {
            // Python 返回 4xx/5xx
            throw new IllegalStateException("Python Agent 调用失败: HTTP " + ex.getStatusCode().value()
                    + ", 响应: " + ex.getResponseBodyAsString(), ex);
        } catch (ResourceAccessException ex) {
            // 连接失败 / 连接超时 / 读超时
            log.error("Python Agent 服务不可达: {}", ex.getMessage());
            throw new IllegalStateException("Python Agent 服务不可达", ex);
        }
    }

    /**
     * Python Agent 请求体（Python 侧字段为 snake_case）。
     */
    record PythonInvokeRequest(
            @JsonProperty("user_id") String userId,
            String message,
            @JsonProperty("session_id") String sessionId) {
    }
}
