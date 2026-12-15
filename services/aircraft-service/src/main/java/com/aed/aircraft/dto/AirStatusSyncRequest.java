package com.aed.aircraft.dto;

/**
 * 飞机状态第三方同步请求体（旧 getAirStatusInfo）。
 *
 * @param modelCode 机型编码（机型 code）
 * @param sortie    架次（字符串，服务层校验是否为数字）
 */
public record AirStatusSyncRequest(String modelCode, String sortie) {
}
