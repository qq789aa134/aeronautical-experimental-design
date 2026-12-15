package com.aed.aircraft.dto;

import java.util.List;

/**
 * 功能项约束条件返回对象：主表字段 + images/attachments 文件引用数组。
 */
public class AircraftFunItemConstraintDetail {

    private String id;
    private String funItemId;
    private String funItemType;
    private Integer sortNo;
    private String pictureName;
    private String pictureCode;
    private String declaration;
    private String conditionText;
    private String importantDegree;
    private List<AircraftConstraintFileItem> images;
    private List<AircraftConstraintFileItem> attachments;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getFunItemId() { return funItemId; }
    public void setFunItemId(String funItemId) { this.funItemId = funItemId; }
    public String getFunItemType() { return funItemType; }
    public void setFunItemType(String funItemType) { this.funItemType = funItemType; }
    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
    public String getPictureName() { return pictureName; }
    public void setPictureName(String pictureName) { this.pictureName = pictureName; }
    public String getPictureCode() { return pictureCode; }
    public void setPictureCode(String pictureCode) { this.pictureCode = pictureCode; }
    public String getDeclaration() { return declaration; }
    public void setDeclaration(String declaration) { this.declaration = declaration; }
    public String getConditionText() { return conditionText; }
    public void setConditionText(String conditionText) { this.conditionText = conditionText; }
    public String getImportantDegree() { return importantDegree; }
    public void setImportantDegree(String importantDegree) { this.importantDegree = importantDegree; }
    public List<AircraftConstraintFileItem> getImages() { return images; }
    public void setImages(List<AircraftConstraintFileItem> images) { this.images = images; }
    public List<AircraftConstraintFileItem> getAttachments() { return attachments; }
    public void setAttachments(List<AircraftConstraintFileItem> attachments) { this.attachments = attachments; }
}
