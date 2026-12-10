package com.enterprise.scaffold.common.vertical;

import com.enterprise.scaffold.common.vertical.mapper.VerticalFieldMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

public class VerticalFieldServiceImpl implements VerticalFieldService {
    private final VerticalFieldMapper mapper;
    private final VerticalFieldProperties properties;

    public VerticalFieldServiceImpl(VerticalFieldMapper mapper, VerticalFieldProperties properties) {
        this.mapper = mapper;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void saveField(String bizType, String bizId, String fieldName, String value) {
        deleteField(bizType, bizId, fieldName);
        if (value == null || value.isEmpty()) {
            return;
        }
        int len = properties.getSegmentLength();
        if (len <= 0) {
            throw new IllegalStateException("纵表分段长度必须大于 0");
        }
        int segmentNo = 1;
        for (int i = 0; i < value.length(); i += len) {
            int end = Math.min(value.length(), i + len);
            VerticalSegmentDO row = new VerticalSegmentDO();
            row.setBizType(bizType);
            row.setBizId(bizId);
            row.setFieldName(fieldName);
            row.setSegmentNo(segmentNo++);
            row.setContent(value.substring(i, end));
            mapper.insert(row);
        }
    }

    @Override
    public String loadField(String bizType, String bizId, String fieldName) {
        LambdaQueryWrapper<VerticalSegmentDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(VerticalSegmentDO::getBizType, bizType)
                .eq(VerticalSegmentDO::getBizId, bizId)
                .eq(VerticalSegmentDO::getFieldName, fieldName)
                .orderByAsc(VerticalSegmentDO::getSegmentNo);
        List<VerticalSegmentDO> rows = mapper.selectList(wrapper);
        if (rows == null || rows.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (VerticalSegmentDO row : rows) {
            if (row.getContent() != null) {
                sb.append(row.getContent());
            }
        }
        return sb.toString();
    }

    @Override
    @Transactional
    public void deleteField(String bizType, String bizId, String fieldName) {
        LambdaQueryWrapper<VerticalSegmentDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(VerticalSegmentDO::getBizType, bizType)
                .eq(VerticalSegmentDO::getBizId, bizId)
                .eq(VerticalSegmentDO::getFieldName, fieldName);
        mapper.delete(wrapper);
    }

    @Override
    @Transactional
    public void deleteBiz(String bizType, String bizId) {
        LambdaQueryWrapper<VerticalSegmentDO> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(VerticalSegmentDO::getBizType, bizType)
                .eq(VerticalSegmentDO::getBizId, bizId);
        mapper.delete(wrapper);
    }
}
