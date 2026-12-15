package com.aed.base.file.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 文件存储配置（前缀 file.storage）。
 * 物理文件存放于 rootPath + bizCode 子目录 + 存储名。
 */
@Component
@ConfigurationProperties(prefix = "file.storage")
public class FileStorageProperties {

    /** 存储根目录，默认 ./data/files（相对服务运行目录）。 */
    private String rootPath = "./data/files";

    public String getRootPath() {
        return rootPath;
    }

    public void setRootPath(String rootPath) {
        this.rootPath = rootPath;
    }
}
