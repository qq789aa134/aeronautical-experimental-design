package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 飞机状态总装同步实体，对应表 {@code aircraft_air_status_sync}
 * （旧 TPRD_T_FUNTESTITEM_ASD_SYNC，第三方装机清单落地）。
 * 同步时按（jxbm,jxjc）全量 delete+insert；llsl/ajsl 保持字符串，计算时再 parse 为整数。
 */
@TableName("aircraft_air_status_sync")
public class AirStatusSyncEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String jxbm;
    private String mc;
    private String xh;
    private String th;
    private String llsl;
    private String ajsl;
    private String jxjc;
    private LocalDateTime createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getJxbm() { return jxbm; }
    public void setJxbm(String jxbm) { this.jxbm = jxbm; }
    public String getMc() { return mc; }
    public void setMc(String mc) { this.mc = mc; }
    public String getXh() { return xh; }
    public void setXh(String xh) { this.xh = xh; }
    public String getTh() { return th; }
    public void setTh(String th) { this.th = th; }
    public String getLlsl() { return llsl; }
    public void setLlsl(String llsl) { this.llsl = llsl; }
    public String getAjsl() { return ajsl; }
    public void setAjsl(String ajsl) { this.ajsl = ajsl; }
    public String getJxjc() { return jxjc; }
    public void setJxjc(String jxjc) { this.jxjc = jxjc; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
