package com.aed.workflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 流程定义版本，对应表 {@code wf_process_model_version}。图内容只存在本表的 {@code bpmn_xml}。
 *
 * <p>主键和 model_id 为 String UUID，库列 CHAR(36)，32 位无横杠。
 */
@TableName("wf_process_model_version")
public class WfProcessModelVersionEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String modelId;
    private Integer version;
    private String bpmnXml;
    private String status;
    private String deploymentId;
    private String engineDefinitionId;
    private String remark;
    private LocalDateTime publishedAt;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getBpmnXml() { return bpmnXml; }
    public void setBpmnXml(String bpmnXml) { this.bpmnXml = bpmnXml; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDeploymentId() { return deploymentId; }
    public void setDeploymentId(String deploymentId) { this.deploymentId = deploymentId; }
    public String getEngineDefinitionId() { return engineDefinitionId; }
    public void setEngineDefinitionId(String engineDefinitionId) { this.engineDefinitionId = engineDefinitionId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
