package com.aed.aircraft.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * 服务间 HTTP 调用配置：提供 RestTemplate（本项目服务组件扫描仅覆盖自身包，bean 需在自身包注册）。
 */
@Configuration
public class RestClientConfig {

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
