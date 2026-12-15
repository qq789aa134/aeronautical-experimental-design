package com.aed.workflow.dto;

/**
 * 发布草稿。请求里带当前 XML 和发布说明。
 */
public class WorkflowDesignPublishRequest {

    private String xml;
    private String remark;

    public String getXml() { return xml; }
    public void setXml(String xml) { this.xml = xml; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
