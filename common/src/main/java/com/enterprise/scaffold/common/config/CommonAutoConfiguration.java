package com.enterprise.scaffold.common.config;

import com.enterprise.scaffold.common.approval.ApprovalFlowService;
import com.enterprise.scaffold.common.approval.ApprovalFlowServiceImpl;
import com.enterprise.scaffold.common.approval.mapper.ApprovalFlowMapper;
import com.enterprise.scaffold.common.approval.mapper.ApprovalRecordMapper;
import com.enterprise.scaffold.common.approval.mapper.ApprovalTodoMapper;
import com.enterprise.scaffold.common.crypto.CryptoProperties;
import com.enterprise.scaffold.common.crypto.RequestCryptoFilter;
import com.enterprise.scaffold.common.vertical.mapper.VerticalFieldMapper;
import com.enterprise.scaffold.common.vertical.VerticalFieldProperties;
import com.enterprise.scaffold.common.vertical.VerticalFieldService;
import com.enterprise.scaffold.common.vertical.VerticalFieldServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.core.Ordered;

@Configuration
@EnableConfigurationProperties({CryptoProperties.class, VerticalFieldProperties.class})
@MapperScan({
        "com.enterprise.scaffold.common.vertical.mapper",
        "com.enterprise.scaffold.common.approval.mapper"
})
public class CommonAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public VerticalFieldService verticalFieldService(VerticalFieldMapper mapper, VerticalFieldProperties properties) {
        return new VerticalFieldServiceImpl(mapper, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public ApprovalFlowService approvalFlowService(ApprovalFlowMapper flowMapper,
                                                   ApprovalRecordMapper recordMapper,
                                                   ApprovalTodoMapper todoMapper) {
        return new ApprovalFlowServiceImpl(flowMapper, recordMapper, todoMapper);
    }

    @Bean
    @ConditionalOnBean(StringRedisTemplate.class)
    public FilterRegistrationBean<RequestCryptoFilter> requestCryptoFilter(CryptoProperties properties,
                                                                           StringRedisTemplate redisTemplate,
                                                                           ObjectMapper objectMapper) {
        FilterRegistrationBean<RequestCryptoFilter> bean = new FilterRegistrationBean<RequestCryptoFilter>();
        bean.setFilter(new RequestCryptoFilter(properties, redisTemplate, objectMapper));
        bean.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
        bean.addUrlPatterns("/*");
        return bean;
    }
}
