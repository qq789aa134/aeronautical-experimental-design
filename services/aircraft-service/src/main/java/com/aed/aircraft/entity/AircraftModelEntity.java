package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("aircraft_models")
public class AircraftModelEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String modelUid;
    private String name;
    private String code;
    private String manufacturer;
    private String type;
    private String status;
    private String description;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getModelUid() { return modelUid; }
    public void setModelUid(String modelUid) { this.modelUid = modelUid; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
