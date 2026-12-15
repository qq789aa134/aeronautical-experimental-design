package com.aed.aircraft.client;

import com.aed.aircraft.entity.AirStatusSyncEntity;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 第三方飞机状态（装机清单）同步客户端。
 * 预留：真实实现需调用第三方接口，按机型编码与架次获取装机清单，当前为模拟实现。
 * 真实调用约定：POST {@code AIR_STATUS_URL}，header {@code {AIR_STATUS_TOKEN_KEY: AIR_STATUS_TOKEN}}，
 * body {@code {platype, plano}}，返回 {@code {success:"true", content:[{jxbm,mc,xh,th,llsl,ajsl,jxjc}]}}。
 * 模拟规则：返回覆盖 ZT-01~ZT-04 与一条无关状态 ZT-99 的样例数据，jxbm/jxjc 按入参填充，
 * 便于任意机型/架次联调同步与开工条件计算。
 */
@Component
public class AirStatusSyncClient {

    /**
     * 按机型编码与架次从第三方获取装机清单。
     *
     * @param modelCode 机型编码（机型 code）
     * @param sortie    架次
     * @return 装机清单（字段与 aircraft_air_status_sync 对应）
     */
    public List<AirStatusSyncEntity> fetchAirStatusList(String modelCode, String sortie) {
        // TODO 预留：真实实现需调用第三方接口 AIR_STATUS_URL，当前为模拟实现
        List<AirStatusSyncEntity> list = new ArrayList<>();
        list.add(row(modelCode, sortie, "ZT-01", "TH-001", "2", "2"));
        list.add(row(modelCode, sortie, "ZT-02", "TH-002", "1", "1"));
        list.add(row(modelCode, sortie, "ZT-03", "TH-003", "1", "1"));
        list.add(row(modelCode, sortie, "ZT-04", "TH-004", "1", "1"));
        // 无关状态编号样例：验证计算时按状态模板 code 精确匹配
        list.add(row(modelCode, sortie, "ZT-99", "TH-099", "5", "5"));
        return list;
    }

    /**
     * 生成一条模拟装机清单记录；主键留空，由同步落库时生成。
     */
    private AirStatusSyncEntity row(String modelCode, String sortie, String xh, String th,
                                    String llsl, String ajsl) {
        AirStatusSyncEntity entity = new AirStatusSyncEntity();
        entity.setJxbm(modelCode);
        entity.setMc("某型试验机");
        entity.setXh(xh);
        entity.setTh(th);
        entity.setLlsl(llsl);
        entity.setAjsl(ajsl);
        entity.setJxjc(sortie);
        return entity;
    }
}
