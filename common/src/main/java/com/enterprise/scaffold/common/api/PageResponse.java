package com.enterprise.scaffold.common.api;

import java.util.Collections;
import java.util.List;

public class PageResponse<T> {
    private long total;
    private int pageNo;
    private int pageSize;
    private List<T> records;

    public PageResponse() {
        this.records = Collections.emptyList();
    }

    public PageResponse(long total, int pageNo, int pageSize, List<T> records) {
        this.total = total;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
        this.records = records == null ? Collections.<T>emptyList() : records;
    }

    public static <T> PageResponse<T> of(long total, int pageNo, int pageSize, List<T> records) {
        return new PageResponse<T>(total, pageNo, pageSize, records);
    }

    public long getTotal() { return total; }
    public void setTotal(long total) { this.total = total; }
    public int getPageNo() { return pageNo; }
    public void setPageNo(int pageNo) { this.pageNo = pageNo; }
    public int getPageSize() { return pageSize; }
    public void setPageSize(int pageSize) { this.pageSize = pageSize; }
    public List<T> getRecords() { return records; }
    public void setRecords(List<T> records) { this.records = records; }
}
