package com.aed.aircraft.dto;

import java.util.List;

/**
 * 结构部件树裁剪请求：机型 ID + 提交的机型结构树。
 */
public record PartTreeTrimRequest(String modelId, List<PartTreeNode> tree) {
}
