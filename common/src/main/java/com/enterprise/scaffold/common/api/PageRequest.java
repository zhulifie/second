package com.enterprise.scaffold.common.api;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

public class PageRequest {
    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = 10;
    public static final int MAX_PAGE_SIZE = 200;

    @Min(value = 1, message = "页码必须从 1 开始")
    private int pageNo = DEFAULT_PAGE_NO;

    @Min(value = 1, message = "每页条数至少为 1")
    @Max(value = MAX_PAGE_SIZE, message = "每页条数不能超过 200")
    private int pageSize = DEFAULT_PAGE_SIZE;

    public int getPageNo() { return pageNo; }
    public void setPageNo(int pageNo) { this.pageNo = pageNo; }
    public int getPageSize() { return pageSize; }
    public void setPageSize(int pageSize) { this.pageSize = pageSize; }
}
