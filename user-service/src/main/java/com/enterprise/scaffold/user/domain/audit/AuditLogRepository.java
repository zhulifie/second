package com.enterprise.scaffold.user.domain.audit;

import com.enterprise.scaffold.common.audit.AuditLog;

public interface AuditLogRepository {
    void save(AuditLog log);
}
