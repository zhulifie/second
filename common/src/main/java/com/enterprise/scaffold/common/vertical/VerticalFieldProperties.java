package com.enterprise.scaffold.common.vertical;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "scaffold.vertical")
public class VerticalFieldProperties {
    /** 单段最大字符数 */
    private int segmentLength = 500;

    public int getSegmentLength() { return segmentLength; }
    public void setSegmentLength(int segmentLength) { this.segmentLength = segmentLength; }
}
