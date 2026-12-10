package com.enterprise.scaffold.user.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.scaffold.user.infrastructure.persistence.dataobject.SysPermissionDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SysPermissionMapper extends BaseMapper<SysPermissionDO> {
}
