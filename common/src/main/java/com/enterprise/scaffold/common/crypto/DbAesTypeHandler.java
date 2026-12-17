package com.enterprise.scaffold.common.crypto;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedJdbcTypes;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * 手机号、邮箱等敏感字段入库加密、出库解密。密钥来自系统属性 scaffold.db.aes-key-base64。
 */
@MappedTypes(String.class)
@MappedJdbcTypes(JdbcType.VARCHAR)
public class DbAesTypeHandler extends BaseTypeHandler<String> {

    /**
     * 启动期校验入口：密钥缺失、为已知开发默认值或长度不合法时抛 IllegalStateException，
     * 由应用启动校验组件调用以 fail-fast，而不是等到首次读写敏感字段才暴露。
     */
    public static void validateConfiguredKey() {
        keyBytes();
    }

    private static byte[] keyBytes() {
        String b64 = System.getProperty("scaffold.db.aes-key-base64");
        if (b64 == null || b64.trim().isEmpty()) {
            b64 = System.getenv("DB_AES_KEY_BASE64");
        }
        return SecretPolicy.requireDbAesKeyBase64(b64);
    }

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, String parameter, JdbcType jdbcType) throws SQLException {
        ps.setString(i, AesUtils.encryptToBase64(keyBytes(), parameter));
    }

    @Override
    public String getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return decrypt(rs.getString(columnName));
    }

    @Override
    public String getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return decrypt(rs.getString(columnIndex));
    }

    @Override
    public String getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return decrypt(cs.getString(columnIndex));
    }

    private String decrypt(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return AesUtils.decryptFromBase64(keyBytes(), value);
    }
}
