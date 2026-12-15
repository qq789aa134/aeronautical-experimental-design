package com.aed.aircraft.client;

import com.aed.common.security.jwt.JwtTokenService;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;

/**
 * 文件服务调用客户端：调用 base-service 文件接口（删除/复制）。
 * 使用内部签发的 JWT 作为服务间调用凭证；
 * 删除为尽力而为（失败仅告警，不影响主流程）；复制为强依赖（失败抛出，由调用方补偿）。
 */
@Component
public class FileCleanupClient {

    private static final Logger log = LoggerFactory.getLogger(FileCleanupClient.class);

    private final RestTemplate restTemplate;
    private final JwtTokenService jwtTokenService;
    private final String baseServiceUrl;

    public FileCleanupClient(RestTemplate restTemplate,
                             JwtTokenService jwtTokenService,
                             @Value("${service.base.url}") String baseServiceUrl) {
        this.restTemplate = restTemplate;
        this.jwtTokenService = jwtTokenService;
        this.baseServiceUrl = baseServiceUrl;
    }

    /**
     * 调用 base-service 删除单个文件（元数据 + 物理文件），失败仅告警不抛出。
     *
     * @param fileId 文件 ID
     */
    public void deleteFile(String fileId) {
        try {
            String token = internalToken("file:delete");
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);
            restTemplate.exchange(baseServiceUrl + "/api/v1/file/" + fileId,
                    HttpMethod.DELETE, new HttpEntity<>(headers), String.class);
        } catch (Exception ex) {
            log.warn("清理文件失败, fileId={}, cause={}", fileId, ex.getMessage());
        }
    }

    /**
     * 调用 base-service 复制单个文件（物理文件 + 元数据），返回新 fileId。
     * 复制失败抛出 IllegalStateException，由调用方决定补偿。
     *
     * @param fileId 源文件 ID
     * @return 新文件 ID
     */
    public String copyFile(String fileId) {
        try {
            String token = internalToken("file:upload");
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);
            JsonNode response = restTemplate.exchange(baseServiceUrl + "/api/v1/file/copy/" + fileId,
                    HttpMethod.POST, new HttpEntity<>(headers), JsonNode.class).getBody();
            if (response == null || !response.path("success").asBoolean()
                    || response.path("data").path("fileId").asText().isBlank()) {
                throw new IllegalStateException("文件复制响应异常: " + response);
            }
            return response.path("data").path("fileId").asText();
        } catch (Exception ex) {
            throw new IllegalStateException("文件复制失败, fileId=" + fileId, ex);
        }
    }

    /**
     * 调用 base-service 文件预览接口获取文件字节（免鉴权接口）。
     * 供功能项 PDF 导出内嵌约束条件图片使用；获取失败抛出 IllegalStateException，由调用方兜底。
     *
     * @param fileId 文件 ID
     * @return 文件字节
     */
    public byte[] fetchFileBytes(String fileId) {
        try {
            byte[] body = restTemplate.getForObject(baseServiceUrl + "/api/v1/file/preview/" + fileId, byte[].class);
            if (body == null) {
                throw new IllegalStateException("文件内容为空");
            }
            return body;
        } catch (Exception ex) {
            throw new IllegalStateException("文件获取失败, fileId=" + fileId, ex);
        }
    }

    /**
     * 签发服务间调用凭证：携带指定权限点的内部 JWT。
     */
    private String internalToken(String permission) {
        return jwtTokenService.generateToken(
                "internal-aircraft-service", "internal-aircraft-service",
                List.of(), List.of(permission));
    }
}
