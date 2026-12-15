package com.aed.aircraft.client;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 第三方 AO 记录客户端（旧 TPRD_T_AO_ECUTION_RECORD 查询）。
 * 预留：真实实现需调用第三方接口，按机型编码与架次获取 AO 执行记录，当前为模拟实现。
 * 模拟规则：返回 GN-001~GN-004、GN-006、GN-008 样例记录；故意不返回 GN-005、GN-007，
 * 用于验证「AO 记录中无当前功能项」的不合格分支。model/sortie 按入参填充。
 */
@Component
public class AoRecordClient {

    /**
     * AO 记录（Mock 不建表）。
     *
     * @param funCode 功能项编码（计算时与功能项 code 匹配）
     * @param funName 功能项名称
     * @param model   机型编码
     * @param sortie  架次
     */
    public record AoRecord(String funCode, String funName, String model, String sortie) {
    }

    /**
     * 按机型编码与架次获取 AO 记录。
     *
     * @param modelCode 机型编码（机型 code）
     * @param sortie    架次
     * @return AO 记录列表
     */
    public List<AoRecord> fetchAoRecords(String modelCode, String sortie) {
        // TODO 预留：真实实现需调用第三方 AO 记录接口，当前为模拟实现
        List<AoRecord> list = new ArrayList<>();
        list.add(new AoRecord("GN-001", "全机地面试验", modelCode, sortie));
        list.add(new AoRecord("GN-002", "动力装置检查", modelCode, sortie));
        list.add(new AoRecord("GN-003", "飞控系统试验", modelCode, sortie));
        list.add(new AoRecord("GN-004", "航电系统试验", modelCode, sortie));
        list.add(new AoRecord("GN-006", "液压系统试验", modelCode, sortie));
        list.add(new AoRecord("GN-008", "交付前检查", modelCode, sortie));
        return list;
    }
}
