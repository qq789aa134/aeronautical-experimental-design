package com.aed.base.file.service;

import com.aed.base.file.config.FileStorageProperties;
import com.aed.base.file.dto.FileItem;
import com.aed.base.file.entity.FileInfoEntity;
import com.aed.base.file.mapper.FileInfoMapper;
import com.aed.common.security.util.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 文件域服务：多文件上传、预览、删除。
 * 物理文件存放于存储根目录 + bizCode 子目录 + uuid 存储名，元数据写入 sys_file_info。
 */
@Service
public class FileDomainService {

    private static final Logger log = LoggerFactory.getLogger(FileDomainService.class);

    /** 单文件上限 100MB。 */
    private static final long MAX_FILE_SIZE = 100L * 1024 * 1024;
    /** 单次上传数量上限 10 个。 */
    private static final int MAX_UPLOAD_COUNT = 10;
    /** 图片类型白名单（扩展名）。 */
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "bmp", "webp");
    /** bizCode 格式：字母数字下划线中划线，防路径穿越。 */
    private static final Pattern BIZ_CODE_PATTERN = Pattern.compile("[a-zA-Z0-9_-]+");

    private final FileInfoMapper fileInfoMapper;
    private final FileStorageProperties storageProperties;

    public FileDomainService(FileInfoMapper fileInfoMapper, FileStorageProperties storageProperties) {
        this.fileInfoMapper = fileInfoMapper;
        this.storageProperties = storageProperties;
    }

    /**
     * 多文件上传：逐个校验（数量、大小、图片白名单）、落盘、写元数据。
     * 单文件失败即抛出 IllegalArgumentException（此前已成功的文件保留）。
     *
     * @param files   上传文件列表
     * @param bizCode 业务标识（上传目录划分用），本业务传 fun_item_constraint
     * @return 上传结果列表（fileId 即 file_info.id）
     */
    public List<FileItem> upload(List<MultipartFile> files, String bizCode) {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("请选择要上传的文件");
        }
        if (files.size() > MAX_UPLOAD_COUNT) {
            throw new IllegalArgumentException("单次最多上传" + MAX_UPLOAD_COUNT + "个文件");
        }
        if (bizCode == null || bizCode.isBlank()) {
            throw new IllegalArgumentException("业务标识不能为空");
        }
        if (!BIZ_CODE_PATTERN.matcher(bizCode).matches()) {
            throw new IllegalArgumentException("业务标识格式不正确");
        }
        for (MultipartFile file : files) {
            validateFile(file);
        }

        String userId = currentUserId();
        List<FileItem> result = new ArrayList<>();
        for (MultipartFile file : files) {
            result.add(saveOne(file, bizCode, userId));
        }
        return result;
    }

    /**
     * 文件预览：查元数据并读取物理文件字节。
     * fileId 不存在或物理文件丢失时抛出 IllegalArgumentException。
     *
     * @param fileId 文件 ID（file_info.id）
     * @return 元数据 + 字节内容
     */
    public FileContent preview(String fileId) {
        FileInfoEntity meta = requireFileExists(fileId);
        Path filePath = resolvePhysicalPath(meta);
        if (!Files.exists(filePath)) {
            throw new IllegalArgumentException("文件不存在");
        }
        try {
            return new FileContent(meta, Files.readAllBytes(filePath));
        } catch (IOException ex) {
            throw new IllegalArgumentException("文件读取失败", ex);
        }
    }

    /**
     * 删除文件：删除元数据记录 + 物理文件。
     * 元数据不存在时幂等返回；物理文件不存在或删除失败不报错（仅记录告警日志）。
     *
     * @param fileId 文件 ID（file_info.id）
     */
    public void delete(String fileId) {
        FileInfoEntity meta = fileInfoMapper.selectById(fileId);
        if (meta == null) {
            return;
        }
        if (meta.getStoragePath() != null && !meta.getStoragePath().isBlank()) {
            try {
                Files.deleteIfExists(resolvePhysicalPath(meta));
            } catch (IOException ex) {
                log.warn("删除物理文件失败, fileId={}, path={}, cause={}",
                        fileId, meta.getStoragePath(), ex.getMessage());
            }
        }
        fileInfoMapper.deleteById(fileId);
    }

    /**
     * 复制文件：物理文件复制为新存储名，元数据写入新记录（新 fileId，bizCode 沿用）。
     * 供业务复制流程使用（如功能点复用复制其约束条件图片/附件）。
     * 源 fileId 不存在或物理文件丢失时抛出 IllegalArgumentException。
     *
     * @param fileId 源文件 ID（file_info.id）
     * @return 新文件的元数据
     */
    public FileInfoEntity copy(String fileId) {
        FileInfoEntity source = requireFileExists(fileId);
        Path sourcePath = resolvePhysicalPath(source);
        if (!Files.exists(sourcePath)) {
            throw new IllegalArgumentException("文件不存在");
        }
        String ext = extensionOf(source.getOriginalName());
        String storedName = UUID.randomUUID().toString().replace("-", "") + (ext.isEmpty() ? "" : "." + ext);
        String storagePath = source.getBizCode() + "/" + storedName;
        Path dir = Paths.get(storageProperties.getRootPath(), source.getBizCode()).toAbsolutePath().normalize();
        Path targetPath = dir.resolve(storedName);
        try {
            Files.createDirectories(dir);
            Files.copy(sourcePath, targetPath);
        } catch (IOException ex) {
            throw new IllegalArgumentException("文件复制失败: " + source.getOriginalName(), ex);
        }
        FileInfoEntity copied = new FileInfoEntity();
        copied.setOriginalName(source.getOriginalName());
        copied.setStoredName(storedName);
        copied.setStoragePath(storagePath);
        copied.setContentType(source.getContentType());
        copied.setFileSize(source.getFileSize());
        copied.setBizCode(source.getBizCode());
        copied.setCreatedBy(currentUserId());
        try {
            fileInfoMapper.insert(copied);
        } catch (RuntimeException ex) {
            try {
                Files.deleteIfExists(targetPath);
            } catch (IOException ignored) {
                log.warn("清理复制失败的物理文件失败: {}", targetPath);
            }
            throw ex;
        }
        return copied;
    }

    /**
     * 组装文件返回项；previewUrl 为相对路径，前端拼接网关/后端前缀。
     */
    public FileItem toFileItem(FileInfoEntity meta) {
        FileItem item = new FileItem();
        item.setFileId(meta.getId());
        item.setOriginalName(meta.getOriginalName());
        item.setFileSize(meta.getFileSize());
        item.setContentType(meta.getContentType());
        item.setPreviewUrl("/file/preview/" + meta.getId());
        return item;
    }

    /**
     * 校验单个上传文件：非空、大小上限、图片类型白名单。
     * 图片判定：扩展名或 contentType 呈现图片特征；图片类文件必须扩展名在白名单且 MIME 为 image/*。
     */
    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("文件不能为空: " + file.getOriginalFilename());
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("文件大小不能超过100MB: " + file.getOriginalFilename());
        }
        String ext = extensionOf(file.getOriginalFilename());
        String contentType = file.getContentType();
        boolean imageLike = IMAGE_EXTENSIONS.contains(ext)
                || (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("image/"));
        if (imageLike && !(IMAGE_EXTENSIONS.contains(ext)
                && (contentType == null || contentType.toLowerCase(Locale.ROOT).startsWith("image/")))) {
            throw new IllegalArgumentException("图片仅支持 jpg/jpeg/png/gif/bmp/webp 格式: " + file.getOriginalFilename());
        }
    }

    /**
     * 保存单个文件：落盘 → 写元数据；写库失败时清理已落盘的物理文件。
     */
    private FileItem saveOne(MultipartFile file, String bizCode, String userId) {
        String originalName = file.getOriginalFilename();
        String ext = extensionOf(originalName);
        String storedName = UUID.randomUUID().toString().replace("-", "") + (ext.isEmpty() ? "" : "." + ext);
        String storagePath = bizCode + "/" + storedName;
        Path dir = Paths.get(storageProperties.getRootPath(), bizCode).toAbsolutePath().normalize();
        Path filePath = dir.resolve(storedName);
        try {
            Files.createDirectories(dir);
            file.transferTo(filePath);
        } catch (IOException ex) {
            throw new IllegalArgumentException("文件保存失败: " + originalName, ex);
        }

        FileInfoEntity meta = new FileInfoEntity();
        meta.setOriginalName(originalName);
        meta.setStoredName(storedName);
        meta.setStoragePath(storagePath);
        meta.setContentType(resolveContentType(file.getContentType(), ext));
        meta.setFileSize(file.getSize());
        meta.setBizCode(bizCode);
        meta.setCreatedBy(userId);
        try {
            fileInfoMapper.insert(meta);
        } catch (RuntimeException ex) {
            try {
                Files.deleteIfExists(filePath);
            } catch (IOException ignored) {
                log.warn("清理写入失败的物理文件失败: {}", filePath);
            }
            throw ex;
        }
        return toFileItem(meta);
    }

    /**
     * 解析 contentType：优先取上传时浏览器声明的 MIME，为空时按扩展名兜底推断。
     */
    private String resolveContentType(String contentType, String ext) {
        if (contentType != null && !contentType.isBlank()) {
            return contentType;
        }
        return switch (ext) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "bmp" -> "image/bmp";
            case "webp" -> "image/webp";
            case "pdf" -> "application/pdf";
            default -> "application/octet-stream";
        };
    }

    /**
     * 取文件名扩展名（不含点，小写），无扩展名返回空字符串。
     */
    private String extensionOf(String originalName) {
        if (originalName == null) {
            return "";
        }
        int dot = originalName.lastIndexOf('.');
        if (dot < 0 || dot == originalName.length() - 1) {
            return "";
        }
        return originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * 解析元数据对应的物理文件绝对路径。
     */
    private Path resolvePhysicalPath(FileInfoEntity meta) {
        return Paths.get(storageProperties.getRootPath()).toAbsolutePath().normalize()
                .resolve(meta.getStoragePath()).normalize();
    }

    /**
     * 校验文件元数据存在，不存在抛出 IllegalArgumentException。
     */
    private FileInfoEntity requireFileExists(String fileId) {
        FileInfoEntity meta = (fileId == null || fileId.isBlank()) ? null : fileInfoMapper.selectById(fileId);
        if (meta == null) {
            throw new IllegalArgumentException("文件不存在");
        }
        return meta;
    }

    /**
     * 当前登录用户 ID，未认证（如网关放行的预览请求）时为 null。
     */
    private String currentUserId() {
        var user = SecurityUtils.getCurrentUser();
        return user == null ? null : user.userId();
    }
}
