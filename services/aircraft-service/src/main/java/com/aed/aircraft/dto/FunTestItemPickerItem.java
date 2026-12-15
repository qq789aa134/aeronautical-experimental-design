package com.aed.aircraft.dto;

/**
 * 功能项选择列表行：仅返回已发布且架次范围匹配的功能项。
 * {@code sortieRange} 为功能项 validity（纯数字=单架次，含 '-'=架次区间）。
 */
public class FunTestItemPickerItem {

    private String funTestItemId;
    private String name;
    private String code;
    private String version;
    private String sortieRange;
    private String itemName;

    public String getFunTestItemId() { return funTestItemId; }
    public void setFunTestItemId(String funTestItemId) { this.funTestItemId = funTestItemId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getSortieRange() { return sortieRange; }
    public void setSortieRange(String sortieRange) { this.sortieRange = sortieRange; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
}
