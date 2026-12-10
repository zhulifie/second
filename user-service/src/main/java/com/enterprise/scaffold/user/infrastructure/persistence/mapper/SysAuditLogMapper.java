package com.enterprise.scaffold.user.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.scaffold.user.infrastructure.persistence.dataobject.SysAuditLogDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SysAuditLogMapper extends BaseMapper<SysAuditLogDO> {
}
