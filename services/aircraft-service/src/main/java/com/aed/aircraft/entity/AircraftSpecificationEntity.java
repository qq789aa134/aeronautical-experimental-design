package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("aircraft_specifications")
public class AircraftSpecificationEntity {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String modelId;
    private String lengthValue;
    private String wingspanValue;
    private String heightValue;
    private String maxSpeedValue;
    private String rangeValue;
    private String ceilingValue;
    private Integer crewCount;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public String getLengthValue() { return lengthValue; }
    public void setLengthValue(String lengthValue) { this.lengthValue = lengthValue; }
    public String getWingspanValue() { return wingspanValue; }
    public void setWingspanValue(String wingspanValue) { this.wingspanValue = wingspanValue; }
    public String getHeightValue() { return heightValue; }
    public void setHeightValue(String heightValue) { this.heightValue = heightValue; }
    public String getMaxSpeedValue() { return maxSpeedValue; }
    public void setMaxSpeedValue(String maxSpeedValue) { this.maxSpeedValue = maxSpeedValue; }
    public String getRangeValue() { return rangeValue; }
    public void setRangeValue(String rangeValue) { this.rangeValue = rangeValue; }
    public String getCeilingValue() { return ceilingValue; }
    public void setCeilingValue(String ceilingValue) { this.ceilingValue = ceilingValue; }
    public Integer getCrewCount() { return crewCount; }
    public void setCrewCount(Integer crewCount) { this.crewCount = crewCount; }
}
