package com.enterprise.scaffold.common.security;

public final class UserContext {
    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<LoginUser>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw new com.enterprise.scaffold.common.api.BizException(
                    com.enterprise.scaffold.common.api.ErrorCode.UNAUTHORIZED);
        }
        return user;
    }

    public static void clear() {
        HOLDER.remove();
    }
}
