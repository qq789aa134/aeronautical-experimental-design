package com.aed.aircraft.dto;

/**
 * 飞机状态总表返回对象（设计 3.7）：仅暴露装机清单业务字段，不包含同步记录审计字段。
 */
public class AirStatusSyncRecord {

    private String id;
    private String jxbm;
    private String mc;
    private String xh;
    private String th;
    private String llsl;
    private String ajsl;
    private String jxjc;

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
}
