package com.aed.aircraft.dto;

/**
 * 开工条件计算请求体（旧 countDirgram）。
 *
 * @param modelId 机型 ID
 * @param sortie  架次（字符串，服务层校验是否为数字）
 * @param isNew   '1' 表示计算前先同步第三方装机清单
 */
public record StartupConditionCalculateRequest(String modelId, String sortie, String isNew) {
}
