package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("aircraft_model_users")
public class AircraftModelUserEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String modelId;
    private String userId;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
}
