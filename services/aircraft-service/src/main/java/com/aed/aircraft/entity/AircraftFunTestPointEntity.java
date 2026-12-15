package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 功能点实体，对应表 {@code aircraft_fun_test_points}。
 * 挂在功能项（{@code fun_test_item_id}）下，{@code test_item_id} 由所属功能项自动带出。
 */
@TableName("aircraft_fun_test_points")
public class AircraftFunTestPointEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String funTestItemId;
    private String testItemId;
    private String pointId;
    private String code;
    private String name;
    private String target;
    private String content;
    private String note;
    private String bindValid;
    private String sequences;
    private String description;
    private String demandId;
    private String validity;
    private String secretLevel;
    private String version;
    private String releaseState;
    private Integer sindex;
    private String createdBy;
    private LocalDateTime createdAt;
    private String releasedBy;
    private LocalDateTime releasedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getFunTestItemId() { return funTestItemId; }
    public void setFunTestItemId(String funTestItemId) { this.funTestItemId = funTestItemId; }
    public String getTestItemId() { return testItemId; }
    public void setTestItemId(String testItemId) { this.testItemId = testItemId; }
    public String getPointId() { return pointId; }
    public void setPointId(String pointId) { this.pointId = pointId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTarget() { return target; }
    public void setTarget(String target) { this.target = target; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getBindValid() { return bindValid; }
    public void setBindValid(String bindValid) { this.bindValid = bindValid; }
    public String getSequences() { return sequences; }
    public void setSequences(String sequences) { this.sequences = sequences; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getDemandId() { return demandId; }
    public void setDemandId(String demandId) { this.demandId = demandId; }
    public String getValidity() { return validity; }
    public void setValidity(String validity) { this.validity = validity; }
    public String getSecretLevel() { return secretLevel; }
    public void setSecretLevel(String secretLevel) { this.secretLevel = secretLevel; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getReleaseState() { return releaseState; }
    public void setReleaseState(String releaseState) { this.releaseState = releaseState; }
    public Integer getSindex() { return sindex; }
    public void setSindex(Integer sindex) { this.sindex = sindex; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getReleasedBy() { return releasedBy; }
    public void setReleasedBy(String releasedBy) { this.releasedBy = releasedBy; }
    public LocalDateTime getReleasedAt() { return releasedAt; }
    public void setReleasedAt(LocalDateTime releasedAt) { this.releasedAt = releasedAt; }
}
