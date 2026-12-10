package com.enterprise.scaffold.common.vertical;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.enterprise.scaffold.common.vertical.mapper.VerticalFieldMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class VerticalFieldServiceImplTest {
    @Test
    public void splitAndJoin() {
        VerticalFieldMapper mapper = Mockito.mock(VerticalFieldMapper.class);
        VerticalFieldProperties properties = new VerticalFieldProperties();
        properties.setSegmentLength(5);
        VerticalFieldServiceImpl service = new VerticalFieldServiceImpl(mapper, properties);

        when(mapper.delete(any(LambdaQueryWrapper.class))).thenReturn(1);
        service.saveField("EMP", "1", "remark", "abcdefghij");
        verify(mapper, times(2)).insert(any(VerticalSegmentDO.class));

        VerticalSegmentDO a = new VerticalSegmentDO();
        a.setSegmentNo(1);
        a.setContent("abcde");
        VerticalSegmentDO b = new VerticalSegmentDO();
        b.setSegmentNo(2);
        b.setContent("fghij");
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Arrays.asList(a, b));
        assertEquals("abcdefghij", service.loadField("EMP", "1", "remark"));
    }
}
