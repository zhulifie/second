package com.enterprise.scaffold.user.application;

import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;

import java.nio.charset.StandardCharsets;

/**
 * 口令强度策略：改密、创建用户、首启引导管理员共用。
 * 长度上限按 BCrypt 的 72 字节输入上限控制，避免超长口令被静默截断。
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    /** 校验新口令；不通过抛 BAD_REQUEST 业务异常。username 可为 null（跳过与用户名相同校验）。 */
    public static void validate(String username, String password) {
        if (password == null || password.trim().isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码不能为空");
        }
        if (password.length() < MIN_LENGTH) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码长度至少 " + MIN_LENGTH + " 位");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码过长，最多 " + MAX_BYTES + " 字节");
        }
        if (username != null && password.equalsIgnoreCase(username.trim())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码不能与用户名相同");
        }
        int classes = 0;
        boolean lower = false;
        boolean upper = false;
        boolean digit = false;
        boolean symbol = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (c >= 'a' && c <= 'z') {
                lower = true;
            } else if (c >= 'A' && c <= 'Z') {
                upper = true;
            } else if (c >= '0' && c <= '9') {
                digit = true;
            } else {
                symbol = true;
            }
        }
        if (lower) classes++;
        if (upper) classes++;
        if (digit) classes++;
        if (symbol) classes++;
        if (classes < 3) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码须包含大写字母、小写字母、数字、符号中的至少三类");
        }
    }
}
