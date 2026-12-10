package com.enterprise.scaffold.admin;

import com.enterprise.scaffold.common.api.GlobalExceptionHandler;
import com.enterprise.scaffold.common.config.CommonAutoConfiguration;
import com.enterprise.scaffold.common.crypto.CryptoProperties;
import com.enterprise.scaffold.common.vertical.VerticalFieldProperties;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({CommonAutoConfiguration.class, GlobalExceptionHandler.class})
@MapperScan("com.enterprise.scaffold.admin.infrastructure.persistence.mapper")
@EnableConfigurationProperties({CryptoProperties.class, VerticalFieldProperties.class})
public class AdminServiceApplication {
    public static void main(String[] args) {
        String dbKey = System.getenv("DB_AES_KEY_BASE64");
        if (dbKey != null) {
            System.setProperty("scaffold.db.aes-key-base64", dbKey);
        }
        SpringApplication.run(AdminServiceApplication.class, args);
    }
}
