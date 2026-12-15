package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("sub_structures")
public class SubStructureEntity {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String structureUid;
    private String modelId;
    private String parentId;
    private String name;
    private String code;
    private String type;
    private String material;
    private String weightValue;
    private String status;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getStructureUid() { return structureUid; }
    public void setStructureUid(String structureUid) { this.structureUid = structureUid; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getMaterial() { return material; }
    public void setMaterial(String material) { this.material = material; }
    public String getWeightValue() { return weightValue; }
    public void setWeightValue(String weightValue) { this.weightValue = weightValue; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
