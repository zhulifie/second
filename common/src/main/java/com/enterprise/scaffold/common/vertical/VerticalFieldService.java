package com.enterprise.scaffold.common.vertical;

/**
 * 超长字段纵表公共领域服务：拆分保存、按序拼接、删除。
 */
public interface VerticalFieldService {
    void saveField(String bizType, String bizId, String fieldName, String value);

    String loadField(String bizType, String bizId, String fieldName);

    void deleteField(String bizType, String bizId, String fieldName);

    void deleteBiz(String bizType, String bizId);
}
