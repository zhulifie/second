package com.enterprise.scaffold.user.infrastructure.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.enterprise.scaffold.common.trace.TraceFilter;
import com.enterprise.scaffold.user.infrastructure.security.JwtProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.ArrayList;
import java.util.List;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class WebConfig implements WebMvcConfigurer {
    /** CORS 白名单：逗号分隔的完整 Origin，来自环境变量 CORS_ALLOWED_ORIGINS（见 application.yml）。为空表示不开放跨域。 */
    @Value("${scaffold.cors.allowed-origins:}")
    private String corsAllowedOrigins;

    @Value("${spring.application.name:user-service}")
    private String serviceName;

    @Bean
    public FilterRegistrationBean<TraceFilter> traceFilter() {
        FilterRegistrationBean<TraceFilter> bean = new FilterRegistrationBean<TraceFilter>();
        bean.setFilter(new TraceFilter(serviceName));
        bean.setOrder(Ordered.HIGHEST_PRECEDENCE);
        bean.addUrlPatterns("/*");
        return bean;
    }

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setOverflow(false);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        List<String> origins = new ArrayList<String>();
        if (corsAllowedOrigins != null) {
            for (String origin : corsAllowedOrigins.split(",")) {
                String trimmed = origin.trim();
                // 白名单只接受完整 Origin，拒绝通配符，避免带凭证跨域全开
                if (!trimmed.isEmpty() && !"*".equals(trimmed)) {
                    origins.add(trimmed);
                }
            }
        }
        if (origins.isEmpty()) {
            return;
        }
        registry.addMapping("/**")
                .allowedOrigins(origins.toArray(new String[0]))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
                .allowedHeaders("Authorization", "Content-Type", "X-Trace-Id",
                        "X-AES-Key", "X-Timestamp", "X-Nonce")
                .exposedHeaders("X-Trace-Id")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
