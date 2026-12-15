package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 功能项实体，对应表 {@code aircraft_fun_test_items}。
 * 挂在试验项（{@code test_item_id}）下，{@code model_id} 由所属试验项自动带出。
 */
@TableName("aircraft_fun_test_items")
public class AircraftFunTestItemEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String testItemId;
    private String modelId;
    private String templateId;
    private String stageId;
    private String code;
    private String name;
    private String description;
    private String testType;
    private String safetyPrecautions;
    private String testModel;
    private String distributionUnit;
    private String validity;
    private String secretLevel;
    private String testEnvironment;
    private String testDuration;
    private String experimentalResources;
    private String personnelRequirements;
    private String preconditions;
    private String version;
    private String releaseState;
    private Integer sindex;
    private Integer allSort;
    private String createdBy;
    private LocalDateTime createdAt;
    private String releasedBy;
    private LocalDateTime releasedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTestItemId() { return testItemId; }
    public void setTestItemId(String testItemId) { this.testItemId = testItemId; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public String getTemplateId() { return templateId; }
    public void setTemplateId(String templateId) { this.templateId = templateId; }
    public String getStageId() { return stageId; }
    public void setStageId(String stageId) { this.stageId = stageId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getTestType() { return testType; }
    public void setTestType(String testType) { this.testType = testType; }
    public String getSafetyPrecautions() { return safetyPrecautions; }
    public void setSafetyPrecautions(String safetyPrecautions) { this.safetyPrecautions = safetyPrecautions; }
    public String getTestModel() { return testModel; }
    public void setTestModel(String testModel) { this.testModel = testModel; }
    public String getDistributionUnit() { return distributionUnit; }
    public void setDistributionUnit(String distributionUnit) { this.distributionUnit = distributionUnit; }
    public String getValidity() { return validity; }
    public void setValidity(String validity) { this.validity = validity; }
    public String getSecretLevel() { return secretLevel; }
    public void setSecretLevel(String secretLevel) { this.secretLevel = secretLevel; }
    public String getTestEnvironment() { return testEnvironment; }
    public void setTestEnvironment(String testEnvironment) { this.testEnvironment = testEnvironment; }
    public String getTestDuration() { return testDuration; }
    public void setTestDuration(String testDuration) { this.testDuration = testDuration; }
    public String getExperimentalResources() { return experimentalResources; }
    public void setExperimentalResources(String experimentalResources) { this.experimentalResources = experimentalResources; }
    public String getPersonnelRequirements() { return personnelRequirements; }
    public void setPersonnelRequirements(String personnelRequirements) { this.personnelRequirements = personnelRequirements; }
    public String getPreconditions() { return preconditions; }
    public void setPreconditions(String preconditions) { this.preconditions = preconditions; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getReleaseState() { return releaseState; }
    public void setReleaseState(String releaseState) { this.releaseState = releaseState; }
    public Integer getSindex() { return sindex; }
    public void setSindex(Integer sindex) { this.sindex = sindex; }
    public Integer getAllSort() { return allSort; }
    public void setAllSort(Integer allSort) { this.allSort = allSort; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getReleasedBy() { return releasedBy; }
    public void setReleasedBy(String releasedBy) { this.releasedBy = releasedBy; }
    public LocalDateTime getReleasedAt() { return releasedAt; }
    public void setReleasedAt(LocalDateTime releasedAt) { this.releasedAt = releasedAt; }
}
