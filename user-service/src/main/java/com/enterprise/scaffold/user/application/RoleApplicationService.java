package com.enterprise.scaffold.user.application;

import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.api.PageResponse;
import com.enterprise.scaffold.common.audit.AuditLog;
import com.enterprise.scaffold.common.security.LoginUser;
import com.enterprise.scaffold.common.security.UserContext;
import com.enterprise.scaffold.common.trace.TraceContext;
import com.enterprise.scaffold.user.domain.audit.AuditLogRepository;
import com.enterprise.scaffold.user.domain.role.RoleRepository;
import com.enterprise.scaffold.user.domain.role.SysRole;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class RoleApplicationService {
    private final RoleRepository roleRepository;
    private final AuditLogRepository auditLogRepository;

    public RoleApplicationService(RoleRepository roleRepository, AuditLogRepository auditLogRepository) {
        this.roleRepository = roleRepository;
        this.auditLogRepository = auditLogRepository;
    }

    public PageResponse<SysRole> page(int pageNo, int pageSize) {
        List<SysRole> all = roleRepository.findAll();
        int from = Math.max(0, (pageNo - 1) * pageSize);
        int to = Math.min(all.size(), from + pageSize);
        List<SysRole> records = from >= all.size() ? new ArrayList<SysRole>() : all.subList(from, to);
        return PageResponse.of(all.size(), pageNo, pageSize, records);
    }

    public List<RoleRepository.PermissionItem> permissions() {
        return roleRepository.findAllPermissions();
    }

    public void assignPermissions(Long roleId, List<Long> permissionIds) {
        if (!roleRepository.findById(roleId).isPresent()) {
            throw new BizException(ErrorCode.NOT_FOUND, "角色不存在");
        }
        roleRepository.replaceRolePermissions(roleId, permissionIds);
        LoginUser current = UserContext.get();
        AuditLog log = new AuditLog();
        if (current != null) {
            log.setUserId(current.getUserId());
            log.setUsername(current.getUsername());
        }
        log.setAction("PERM_ASSIGN");
        log.setDetail("给角色 " + roleId + " 分配权限");
        log.setTraceId(TraceContext.currentTraceId());
        log.setCreatedTime(LocalDateTime.now());
        auditLogRepository.save(log);
    }
}
