package com.aed.base.file.service;

import com.aed.base.file.entity.FileInfoEntity;

/**
 * 文件预览结果：元数据 + 字节内容。
 *
 * @param meta    文件元数据
 * @param content 文件字节内容
 */
public record FileContent(FileInfoEntity meta, byte[] content) {
}
