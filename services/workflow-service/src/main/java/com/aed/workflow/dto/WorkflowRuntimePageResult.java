package com.aed.workflow.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 流程实例分页结果。
 */
public class WorkflowRuntimePageResult {

    private List<WorkflowRuntimeInstanceView> records = new ArrayList<>();
    private long total;
    private int page;
    private int pageSize;

    public List<WorkflowRuntimeInstanceView> getRecords() { return records; }
    public void setRecords(List<WorkflowRuntimeInstanceView> records) { this.records = records; }
    public long getTotal() { return total; }
    public void setTotal(long total) { this.total = total; }
    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }
    public int getPageSize() { return pageSize; }
    public void setPageSize(int pageSize) { this.pageSize = pageSize; }
}
