package com.enterprise.scaffold.common.crypto;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedJdbcTypes;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Base64;

/**
 * 手机号、邮箱等敏感字段入库加密、出库解密。密钥来自系统属性 scaffold.db.aes-key-base64。
 */
@MappedTypes(String.class)
@MappedJdbcTypes(JdbcType.VARCHAR)
public class DbAesTypeHandler extends BaseTypeHandler<String> {

    private static byte[] keyBytes() {
        String b64 = System.getProperty("scaffold.db.aes-key-base64");
        if (b64 == null || b64.trim().isEmpty()) {
            b64 = System.getenv("DB_AES_KEY_BASE64");
        }
        if (b64 == null || b64.trim().isEmpty()) {
            throw new IllegalStateException("未配置 DB_AES_KEY_BASE64 / scaffold.db.aes-key-base64");
        }
        return Base64.getDecoder().decode(b64.trim());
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
