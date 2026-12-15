package com.aed.sortie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDate;

@TableName("flight_sorties")
public class FlightSortieEntity {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String sortieUid;
    private String modelId;
    private String sortieNumber;
    private String tailNumber;
    private String status;
    private Integer totalFlightHours;
    private LocalDate lastFlightDate;
    private LocalDate nextMaintenanceDate;
    private String location;
    private String pilotName;
    private String notes;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getSortieUid() { return sortieUid; }
    public void setSortieUid(String sortieUid) { this.sortieUid = sortieUid; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public String getSortieNumber() { return sortieNumber; }
    public void setSortieNumber(String sortieNumber) { this.sortieNumber = sortieNumber; }
    public String getTailNumber() { return tailNumber; }
    public void setTailNumber(String tailNumber) { this.tailNumber = tailNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getTotalFlightHours() { return totalFlightHours; }
    public void setTotalFlightHours(Integer totalFlightHours) { this.totalFlightHours = totalFlightHours; }
    public LocalDate getLastFlightDate() { return lastFlightDate; }
    public void setLastFlightDate(LocalDate lastFlightDate) { this.lastFlightDate = lastFlightDate; }
    public LocalDate getNextMaintenanceDate() { return nextMaintenanceDate; }
    public void setNextMaintenanceDate(LocalDate nextMaintenanceDate) { this.nextMaintenanceDate = nextMaintenanceDate; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getPilotName() { return pilotName; }
    public void setPilotName(String pilotName) { this.pilotName = pilotName; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
