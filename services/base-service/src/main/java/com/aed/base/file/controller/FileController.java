package com.aed.base.file.controller;

import com.aed.base.file.dto.FileItem;
import com.aed.base.file.service.FileContent;
import com.aed.base.file.service.FileDomainService;
import com.aed.common.web.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 文件控制器：多文件上传、预览、删除（最小公共文件能力）。
 * 预览接口免鉴权（网关与安全白名单放行 /api/v1/file/preview/**），供 img 标签直连。
 */
@RestController
@RequestMapping("/api/v1/file")
public class FileController {

    private final FileDomainService fileDomainService;
    private final ObjectMapper objectMapper;

    public FileController(FileDomainService fileDomainService, ObjectMapper objectMapper) {
        this.fileDomainService = fileDomainService;
        this.objectMapper = objectMapper;
    }

    /**
     * 多文件上传：files 同名多值，bizCode 本业务传 fun_item_constraint。
     * 返回的 fileId 用于后续约束条件保存时提交。
     */
    @PreAuthorize("hasAuthority('file:upload')")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<List<FileItem>> upload(@RequestParam("files") List<MultipartFile> files,
                                              @RequestParam("bizCode") String bizCode) {
        try {
            return ApiResponse.ok(fileDomainService.upload(files, bizCode));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 文件预览：图片按 contentType 返回 inline 字节流；其他类型返回附件下载流。
     * fileId 不存在返回 404 + 统一错误结构。
     */
    @GetMapping("/preview/{fileId}")
    public ResponseEntity<byte[]> preview(@PathVariable("fileId") String fileId) {
        try {
            FileContent content = fileDomainService.preview(fileId);
            String contentType = content.meta().getContentType() != null
                    ? content.meta().getContentType()
                    : MediaType.APPLICATION_OCTET_STREAM_VALUE;
            MediaType mediaType = parseMediaType(contentType);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(mediaType);
            ContentDisposition disposition = mediaType.getType().equals("image")
                    ? ContentDisposition.inline().filename(content.meta().getOriginalName(), StandardCharsets.UTF_8).build()
                    : ContentDisposition.attachment().filename(content.meta().getOriginalName(), StandardCharsets.UTF_8).build();
            headers.setContentDisposition(disposition);
            return new ResponseEntity<>(content.content(), headers, HttpStatus.OK);
        } catch (IllegalArgumentException ex) {
            return notFound(ex.getMessage());
        }
    }

    /**
     * 删除文件：删除元数据记录 + 物理文件（物理文件不存在不报错，幂等）。
     */
    @PreAuthorize("hasAuthority('file:delete')")
    @DeleteMapping("/{fileId}")
    public ApiResponse<Void> delete(@PathVariable("fileId") String fileId) {
        try {
            fileDomainService.delete(fileId);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 复制文件：物理文件复制为新存储名并写入新元数据记录，返回新 fileId。
     * 供业务复制流程（如功能点复用复制约束条件图片/附件）与服务间调用使用。
     */
    @PreAuthorize("hasAuthority('file:upload')")
    @PostMapping("/copy/{fileId}")
    public ApiResponse<FileItem> copy(@PathVariable("fileId") String fileId) {
        try {
            return ApiResponse.ok(fileDomainService.toFileItem(fileDomainService.copy(fileId)));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 解析 MIME 类型，非法值兜底为二进制流。
     */
    private MediaType parseMediaType(String contentType) {
        try {
            return MediaType.parseMediaType(contentType);
        } catch (Exception ex) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    /**
     * 组装 404 + 统一错误 JSON 响应。
     */
    private ResponseEntity<byte[]> notFound(String message) {
        try {
            byte[] body = objectMapper.writeValueAsBytes(ApiResponse.fail(message));
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body);
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
