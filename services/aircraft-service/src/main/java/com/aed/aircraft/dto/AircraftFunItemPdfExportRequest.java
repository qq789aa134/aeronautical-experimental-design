package com.aed.aircraft.dto;

import java.util.List;

/**
 * 功能项 PDF 批量导出请求：一个或多个功能项主键 ID（按数组顺序导出，重复 ID 去重）。
 */
public class AircraftFunItemPdfExportRequest {

    private List<String> ids;

    public List<String> getIds() {
        return ids;
    }

    public void setIds(List<String> ids) {
        this.ids = ids;
    }
}
