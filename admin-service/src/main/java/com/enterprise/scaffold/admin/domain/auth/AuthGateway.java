package com.enterprise.scaffold.admin.domain.auth;

import com.enterprise.scaffold.common.security.LoginUser;

public interface AuthGateway {
    LoginUser currentUser(String authorization);
}
