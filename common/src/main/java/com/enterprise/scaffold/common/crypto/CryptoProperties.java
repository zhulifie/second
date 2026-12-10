package com.enterprise.scaffold.common.crypto;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "scaffold.crypto")
public class CryptoProperties {
    /** 是否默认开启出入参加密 */
    private boolean enabled = true;
    /** RSA 私钥 PEM，多行可用 \n */
    private String rsaPrivateKeyPem = "";
    /** RSA 公钥 PEM，给前端使用 */
    private String rsaPublicKeyPem = "";
    /** 防重放时间窗（秒） */
    private long replayWindowSeconds = 300;
    /** 需要加解密的路径前缀，逗号分隔；空表示全部（排除白名单） */
    private String includePathPrefixes = "/api/";
    /** 不加解密的路径，逗号分隔 */
    private String excludePaths = "/actuator,/v3/api-docs,/swagger-ui,/api/crypto/public-key";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getRsaPrivateKeyPem() { return rsaPrivateKeyPem; }
    public void setRsaPrivateKeyPem(String rsaPrivateKeyPem) { this.rsaPrivateKeyPem = rsaPrivateKeyPem; }
    public String getRsaPublicKeyPem() { return rsaPublicKeyPem; }
    public void setRsaPublicKeyPem(String rsaPublicKeyPem) { this.rsaPublicKeyPem = rsaPublicKeyPem; }
    public long getReplayWindowSeconds() { return replayWindowSeconds; }
    public void setReplayWindowSeconds(long replayWindowSeconds) { this.replayWindowSeconds = replayWindowSeconds; }
    public String getIncludePathPrefixes() { return includePathPrefixes; }
    public void setIncludePathPrefixes(String includePathPrefixes) { this.includePathPrefixes = includePathPrefixes; }
    public String getExcludePaths() { return excludePaths; }
    public void setExcludePaths(String excludePaths) { this.excludePaths = excludePaths; }
}
