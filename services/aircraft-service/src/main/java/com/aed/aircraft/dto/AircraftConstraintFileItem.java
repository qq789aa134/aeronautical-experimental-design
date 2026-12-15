package com.aed.aircraft.dto;

/**
 * 约束条件文件引用项（images/attachments 数组元素）。
 */
public class AircraftConstraintFileItem {

    private String fileId;
    private String originalName;
    private String previewUrl;

    public String getFileId() { return fileId; }
    public void setFileId(String fileId) { this.fileId = fileId; }
    public String getOriginalName() { return originalName; }
    public void setOriginalName(String originalName) { this.originalName = originalName; }
    public String getPreviewUrl() { return previewUrl; }
    public void setPreviewUrl(String previewUrl) { this.previewUrl = previewUrl; }
}
