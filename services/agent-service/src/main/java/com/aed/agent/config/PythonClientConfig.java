package com.aed.agent.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Python Agent 调用配置：注册 RestClient 并设置超时。
 * 默认请求工厂无超时限制，Agent 类接口耗时可能较长，必须显式配置超时。
 */
@Configuration
public class PythonClientConfig {

    /**
     * 调用 Python Agent 的 RestClient（bean 名 pythonRestClient）。
     */
    @Bean
    public RestClient pythonRestClient(
            @Value("${service.python.url}") String pythonUrl,
            @Value("${service.python.connect-timeout:5000}") int connectTimeout,
            @Value("${service.python.read-timeout:300000}") int readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        return RestClient.builder()
                .baseUrl(pythonUrl)
                .requestFactory(factory)
                .build();
    }
}
