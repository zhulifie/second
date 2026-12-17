package com.enterprise.scaffold.user.infrastructure.config;

import com.enterprise.scaffold.common.crypto.DbAesTypeHandler;
import com.enterprise.scaffold.common.crypto.SecretPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * 启动期密钥 fail-fast 校验（user-service 侧）：
 * service-token 与 DB AES 密钥为空/过短/为已知开发默认值时拒绝启动。
 * JWT secret 在 JwtTokenService 构造时校验，crypto RSA 私钥在 RequestCryptoFilter 构造时校验。
 */
@Component
public class SecretStartupValidator {

    private final String serviceToken;
    private final String dbAesKeyBase64;

    public SecretStartupValidator(@Value("${scaffold.service-token:}") String serviceToken,
                                  @Value("${scaffold.db.aes-key-base64:}") String dbAesKeyBase64) {
        this.serviceToken = serviceToken;
        this.dbAesKeyBase64 = dbAesKeyBase64;
    }

    @PostConstruct
    public void validate() {
        SecretPolicy.requireServiceToken(serviceToken);
        // DbAesTypeHandler 由 MyBatis 实例化、读系统属性/环境变量；把 Spring 配置桥接过去，
        // 这样 yml 中 scaffold.db.aes-key-base64 与 DB_AES_KEY_BASE64 任一来源都生效。
        if (dbAesKeyBase64 != null && !dbAesKeyBase64.trim().isEmpty()) {
            System.setProperty("scaffold.db.aes-key-base64", dbAesKeyBase64.trim());
        }
        DbAesTypeHandler.validateConfiguredKey();
    }
}
