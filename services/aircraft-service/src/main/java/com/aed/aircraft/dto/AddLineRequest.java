package com.aed.aircraft.dto;

/**
 * 加前置关系请求体（旧 beforeFunTest）。
 * 方向语义：funItemId 为当前功能项，beforeFunItemId 为其前置功能项。
 *
 * @param modelId        机型 ID
 * @param sortie         架次（字符串，服务层校验是否为数字）
 * @param funItemId      当前功能项 ID
 * @param beforeFunItemId 前置功能项 ID
 */
public record AddLineRequest(String modelId, String sortie, String funItemId, String beforeFunItemId) {
}
