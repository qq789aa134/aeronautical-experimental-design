package com.aed.aircraft.dto;

import java.util.List;

/**
 * 排序请求：批量保存列表内排序号（sindex）。
 */
public record SortRequest(List<SortItem> items) {

    /**
     * 单条排序项：目标数据 ID 与序号。
     */
    public record SortItem(String id, Integer sindex) {
    }
}
