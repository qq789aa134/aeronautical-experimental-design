package com.aed.aircraft.dto;

import java.util.List;

/**
 * 保存节点布局请求体：保存该（机型,架次）下各功能项节点的画布位置。
 * 坐标为节点左上角，向右为 x 正方向、向下为 y 正方向（像素），与前端 X6 画布一致；
 * 节点宽高固定 176×72，由前端约定、不落库。
 * 仅更新节点坐标：不修改连线、不重置 startup_satisfied。
 *
 * @param modelId 机型 ID
 * @param sortie  架次（字符串，服务层校验是否为数字）
 * @param nodes   要落库的节点坐标列表（至少 1 条）
 */
public record SaveNodeLayoutRequest(String modelId, String sortie, List<NodePosition> nodes) {

    /**
     * 单个功能项节点的画布位置。
     *
     * @param funTestItemId 功能项 ID（同一（机型,架次）下唯一）
     * @param x             左上角横坐标（像素）
     * @param y             左上角纵坐标（像素）
     */
    public record NodePosition(String funTestItemId, Integer x, Integer y) {
    }
}
