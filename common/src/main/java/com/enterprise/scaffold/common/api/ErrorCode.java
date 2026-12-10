package com.enterprise.scaffold.common.api;

public enum ErrorCode {
    SUCCESS(0, "success"),
    BAD_REQUEST(40000, "请求参数错误"),
    UNAUTHORIZED(40100, "未登录或登录已失效"),
    FORBIDDEN(40300, "无权限"),
    HORIZONTAL_FORBIDDEN(40301, "无权访问该数据"),
    NOT_FOUND(40400, "资源不存在"),
    CONFLICT(40900, "资源冲突"),
    LOGIN_LOCKED(40101, "登录失败次数过多，账号已锁定"),
    LOGIN_FAILED(40102, "用户名或密码错误"),
    REPLAY_REJECTED(40001, "请求已过期或重复提交"),
    DECRYPT_FAILED(40002, "请求解密失败"),
    SERVICE_AUTH_FAILED(40103, "服务间调用凭证无效"),
    INTERNAL_ERROR(50000, "系统繁忙，请稍后重试"),
    EXPORT_NOT_READY(42001, "导出尚未完成"),
    EXPORT_FILE_MISSING(42002, "导出文件不存在");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
