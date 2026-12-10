package com.enterprise.scaffold.admin.interfaces.aop;

import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.RequirePermission;
import com.enterprise.scaffold.common.security.UserContext;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class PermissionAspect {
    @Before("@annotation(requirePermission)")
    public void check(RequirePermission requirePermission) {
        LoginUser user = UserContext.require();
        if (user.isSuperAdmin()) {
            return;
        }
        for (String code : requirePermission.value()) {
            if (user.hasPermission(code)) {
                return;
            }
        }
        throw new BizException(ErrorCode.FORBIDDEN);
    }
}
