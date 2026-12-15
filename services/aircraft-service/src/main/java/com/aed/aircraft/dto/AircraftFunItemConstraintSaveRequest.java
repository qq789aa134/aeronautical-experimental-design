package com.aed.aircraft.dto;

import java.util.List;

/**
 * 功能项约束条件新增/编辑请求体。
 * imageFileIds/attachmentFileIds 为已上传文件的 fileId 数组，保存时按数组顺序写入文件子表。
 */
public class AircraftFunItemConstraintSaveRequest {

    private String funItemId;
    private String funItemType;
    private Integer sortNo;
    private String pictureName;
    private String pictureCode;
    private String declaration;
    private String conditionText;
    private String importantDegree;
    private List<String> imageFileIds;
    private List<String> attachmentFileIds;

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
    public List<String> getImageFileIds() { return imageFileIds; }
    public void setImageFileIds(List<String> imageFileIds) { this.imageFileIds = imageFileIds; }
    public List<String> getAttachmentFileIds() { return attachmentFileIds; }
    public void setAttachmentFileIds(List<String> attachmentFileIds) { this.attachmentFileIds = attachmentFileIds; }
}
