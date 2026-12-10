package com.enterprise.scaffold.common.vertical;

public class VerticalSegment {
    private Long id;
    private String bizType;
    private String bizId;
    private String fieldName;
    private int segmentNo;
    private String content;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }
    public String getBizId() { return bizId; }
    public void setBizId(String bizId) { this.bizId = bizId; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public int getSegmentNo() { return segmentNo; }
    public void setSegmentNo(int segmentNo) { this.segmentNo = segmentNo; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
}
