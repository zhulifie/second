package com.enterprise.scaffold.user.infrastructure.persistence.repository;

import com.enterprise.scaffold.common.audit.AuditLog;
import com.enterprise.scaffold.user.domain.audit.AuditLogRepository;
import com.enterprise.scaffold.user.infrastructure.persistence.dataobject.SysAuditLogDO;
import com.enterprise.scaffold.user.infrastructure.persistence.mapper.SysAuditLogMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public class AuditLogRepositoryImpl implements AuditLogRepository {
    private final SysAuditLogMapper mapper;

    public AuditLogRepositoryImpl(SysAuditLogMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void save(AuditLog log) {
        SysAuditLogDO row = new SysAuditLogDO();
        row.setUserId(log.getUserId());
        row.setUsername(log.getUsername());
        row.setAction(log.getAction());
        row.setDetail(log.getDetail());
        row.setIp(log.getIp());
        row.setTraceId(log.getTraceId());
        row.setCreatedTime(log.getCreatedTime() == null ? LocalDateTime.now() : log.getCreatedTime());
        mapper.insert(row);
    }
}
