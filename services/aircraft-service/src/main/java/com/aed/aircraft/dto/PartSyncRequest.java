package com.aed.aircraft.dto;

/**
 * 结构部件同步请求：机型编号 + 创建人（创建人由本系统录入）。
 */
public record PartSyncRequest(String modelCode, String createdBy) {
}
