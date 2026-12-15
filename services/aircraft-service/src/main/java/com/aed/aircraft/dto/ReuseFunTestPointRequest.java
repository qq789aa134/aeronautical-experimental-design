package com.aed.aircraft.dto;

/**
 * 功能点复用请求体：把源功能点复制到目标功能项下（连同其约束条件、图片/附件文件）。
 *
 * @param sourcePointId   源功能点 ID
 * @param targetFunItemId 目标功能项 ID
 */
public record ReuseFunTestPointRequest(String sourcePointId, String targetFunItemId) {
}
